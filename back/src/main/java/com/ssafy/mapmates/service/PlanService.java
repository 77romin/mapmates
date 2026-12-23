package com.ssafy.mapmates.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.common.PageResponse;
import com.ssafy.mapmates.common.PageResponse.Paging;
import com.ssafy.mapmates.dao.PlanDao;
import com.ssafy.mapmates.dto.plan.CityRow;
import com.ssafy.mapmates.dto.plan.Plan;
import com.ssafy.mapmates.dto.plan.PlanItem;
import com.ssafy.mapmates.dto.plan.PlanItemRequest;
import com.ssafy.mapmates.dto.plan.PlanItemResponse;
import com.ssafy.mapmates.dto.plan.PlanRequest;
import com.ssafy.mapmates.dto.plan.PlanResponse;
import com.ssafy.mapmates.dto.plan.PlanSummaryResponse;
import com.ssafy.mapmates.dto.plan.PlanSummaryRow;

import com.ssafy.mapmates.event.PlanItemsChangedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;

/**
 * 여행 일정 B1~B5. 날짜와 방문 시각은 여행지 현지 기준으로 받고, 방문 시각은 UTC 로 바꿔 저장한다.
 * 일정 항목은 수정(B4) 때 통째로 받는다. id 가 있으면 고치고, 없으면 새로 넣고, 빠진 항목은 지운다.
 */
@Service
@RequiredArgsConstructor
public class PlanService {
    static final String DOMESTIC_TIME_ZONE = "Asia/Seoul";
    static final String DOMESTIC_COUNTRY = "KR";
    static final String DEFAULT_CURRENCY = "KRW";

    private final PlanDao planDao;
    private final PlanCountries countries;
    private final ApplicationEventPublisher events;

    /** B1 내 일정 목록 */
    @Transactional(readOnly = true)
    public PageResponse<PlanSummaryResponse> list(int memberId, Integer page, Integer size) {
        Paging paging = Paging.of(page, size);
        List<PlanSummaryResponse> items = planDao.findByMember(memberId, paging.size(), paging.offset()).stream()
                .map(PlanService::toSummary)
                .toList();
        return PageResponse.of(items, paging, planDao.countByMember(memberId));
    }

    /** B2 일정 상세 */
    @Transactional(readOnly = true)
    public PlanResponse get(int memberId, int planId) {
        return toResponse(findOwned(memberId, planId));
    }

    /** B3 일정 등록 */
    @Transactional
    public PlanResponse create(int memberId, PlanRequest req) {
        Plan plan = resolveRegion(req);
        plan.setMemberId(memberId);
        String country = applyRegion(plan);
        List<PlanItem> items = toItems(req.items(), plan);
        savePlaces(plan, items, country);

        planDao.insert(plan);
        items.forEach(it -> it.setPlanId(plan.getId()));
        if (!items.isEmpty()) planDao.insertItems(items);
        return toResponse(planDao.findById(plan.getId()));
    }

    /** B4 일정 수정 */
    @Transactional
    public PlanResponse update(int memberId, int planId, PlanRequest req) {
        Plan saved = findOwned(memberId, planId);
        if (req.version() == null) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "수정할 때는 version 을 함께 보내 주세요");
        }
        Plan plan = resolveRegion(req);
        plan.setId(planId);
        plan.setMemberId(memberId);
        plan.setVersion(req.version());
        String country = applyRegion(plan);
        if (saved.getPostId() != null && regionOrCurrencyChanged(saved, plan)) {
            throw new ApiException(ErrorCode.PLAN_POST_FIXED);
        }
        List<PlanItem> items = toItems(req.items(), plan);
        savePlaces(plan, items, country);

        // version 이 맞을 때만 고친다. 먼저 고친 사람이 있으면 0 줄이 바뀐다.
        // 이 UPDATE 가 일정 줄을 잠가서, 끝날 때까지 같은 일정에 동행 요청(D1)이 끼어들지 못한다.
        // 그래서 잠금 목록은 UPDATE 다음에 읽는다. 아래에서 막히면 트랜잭션째 되돌린다.
        if (planDao.updateIfVersion(plan) == 0) throw new ApiException(ErrorCode.PLAN_VERSION_CONFLICT);

        // 지금 저장된 항목과 비교해 고칠 것, 넣을 것, 지울 것을 나눈다.
        Map<Integer, PlanItem> before = new HashMap<>();
        planDao.findItems(planId).forEach(it -> before.put(it.getId(), it));
        Set<Integer> locked = new HashSet<>(planDao.findLockedItemIds(planId));

        List<PlanItem> toInsert = new ArrayList<>();
        List<PlanItem> toUpdate = new ArrayList<>();
        Set<Integer> kept = new HashSet<>();
        for (PlanItem it : items) {
            it.setPlanId(planId);
            if (it.getId() == null) {
                toInsert.add(it);
                continue;
            }
            PlanItem old = before.get(it.getId());
            if (old == null || !kept.add(it.getId())) throw new ApiException(ErrorCode.PLAN_ITEM_NOT_FOUND);
            if (locked.contains(it.getId()) && changedCore(old, it)) throw new ApiException(ErrorCode.PLAN_ITEM_LOCKED);
            toUpdate.add(it);
        }
        Set<Integer> toDelete = new HashSet<>(before.keySet());
        toDelete.removeAll(kept);
        if (!toDelete.isEmpty()) {
            if (toDelete.stream().anyMatch(locked::contains)) throw new ApiException(ErrorCode.PLAN_ITEM_LOCKED);
            // 거절·취소·만료된 요청이라도 기록(FK)이 남아 있으면 지울 수 없다.
            if (planDao.findReferencedItemIds(planId).stream().anyMatch(toDelete::contains)) {
                throw new ApiException(ErrorCode.PLAN_ITEM_REFERENCED);
            }
            planDao.deleteItems(planId, toDelete);
        }
        if (!toUpdate.isEmpty()) planDao.updateItems(toUpdate);
        if (!toInsert.isEmpty()) planDao.insertItems(toInsert);
        Set<Integer> removed = new HashSet<>();
        before.values().forEach(it -> removed.add(it.getAttractionNo()));
        items.forEach(it -> removed.remove(it.getAttractionNo()));
        if (!removed.isEmpty()) planDao.deleteUnusedPins(removed, memberId);
        // 모집글이 붙은 일정에서 열린 일정을 지우거나 비공개로 바꿨으면, 모집글이 열린 일정 없이 OPEN 으로 남지 않게 한다
        if (saved.getPostId() != null) events.publishEvent(new PlanItemsChangedEvent(planId));
        return toResponse(planDao.findById(planId));
    }

    /** B5 일정 삭제 */
    @Transactional
    public void delete(int memberId, int planId) {
        Plan plan = findOwned(memberId, planId);
        if (plan.getPostId() != null) throw new ApiException(ErrorCode.PLAN_HAS_POST);
        var places = planDao.findItems(planId).stream().map(PlanItem::getAttractionNo).toList();
        planDao.delete(planId);
        if (!places.isEmpty()) planDao.deleteUnusedPins(places, memberId);
    }

    // ---------------------------------------------------------------------
    // 검증과 변환
    // ---------------------------------------------------------------------

    /** 내 일정과 항목. 모집글(C3·C4)이 쓴다. 없는 일정은 404, 남의 일정은 403. */
    @Transactional(readOnly = true)
    public Plan requireOwnedPlan(int memberId, int planId) {
        return findOwned(memberId, planId);
    }

    @Transactional(readOnly = true)
    public List<PlanItem> items(int planId) {
        return planDao.findItems(planId);
    }

    /** 없는 일정은 404, 남의 일정은 403. */
    private Plan findOwned(int memberId, int planId) {
        Plan plan = planDao.findById(planId);
        if (plan == null) throw new ApiException(ErrorCode.PLAN_NOT_FOUND);
        if (plan.getMemberId() != memberId) throw new ApiException(ErrorCode.FORBIDDEN);
        return plan;
    }

    private Plan resolveRegion(PlanRequest req) {
        Plan plan = toPlan(req);
        if (req.cityId() == null && req.countryCode() != null) {
            var country = countries.require(req.countryCode(), req.timeZone());
            var zone = country.zones().stream().filter(z -> z.id().equals(req.timeZone())).findFirst().orElseThrow();
            planDao.ensureCountry(country.code(), country.label(), country.english());
            planDao.ensureRegion(country.code(), country.label(), zone.id(), zone.lat(), zone.lng());
            plan.setCityId(planDao.findRegion(country.code(), zone.id()));
        }
        return plan;
    }

    /** 요청의 일정 정보 부분을 검사하고 Plan 으로 바꾼다. */
    static Plan toPlan(PlanRequest req) {
        boolean overseas = req.cityId() != null || req.countryCode() != null;
        boolean domestic = req.areaCode() != null;
        if (overseas == domestic || (req.siGunGuCode() != null && !domestic)
                || (req.cityId() != null && req.countryCode() != null)) {
            throw new ApiException(ErrorCode.PLAN_REGION_INVALID);
        }
        if (req.endDate().isBefore(req.startDate())) throw new ApiException(ErrorCode.PLAN_PERIOD_INVALID);

        Plan plan = new Plan();
        plan.setTitle(req.title().trim());
        plan.setCityId(req.cityId());
        plan.setAreaCode(req.areaCode());
        plan.setSiGunGuCode(req.siGunGuCode());
        plan.setStartDate(req.startDate());
        plan.setEndDate(req.endDate());
        plan.setCurrency(req.currency() == null ? DEFAULT_CURRENCY : req.currency());
        plan.setMemo(blankToNull(req.description()));
        return plan;
    }

    /**
     * 항목을 검사하고 PlanItem 으로 바꾼다.
     * 끝이 시작보다 뒤인지, 여행 기간 안인지, 서로 겹치지 않는지 본다. dayNo 는 날짜로 다시 계산한다.
     */
    static List<PlanItem> toItems(List<PlanItemRequest> reqs, Plan plan) {
        ZoneId zone = ZoneId.of(plan.getTimeZone());
        List<PlanItem> items = new ArrayList<>();
        for (PlanItemRequest r : reqs) {
            if (!r.endAt().isAfter(r.startAt())) throw new ApiException(ErrorCode.PLAN_ITEM_TIME_INVALID);
            LocalDate day = r.startAt().toLocalDate();
            // 끝 시각은 다음 날 0시까지 허용한다 (예: 22:00~24:00).
            LocalDateTime periodEnd = plan.getEndDate().plusDays(1).atStartOfDay();
            if (day.isBefore(plan.getStartDate()) || r.endAt().isAfter(periodEnd)) {
                throw new ApiException(ErrorCode.PLAN_ITEM_OUT_OF_PERIOD);
            }

            PlanItem it = new PlanItem();
            it.setId(r.id());
            it.setDayNo((int) ChronoUnit.DAYS.between(plan.getStartDate(), day) + 1);
            it.setSeq(r.seq());
            if ((r.attractionNo() == null) == (r.pin() == null)) {
                throw new ApiException(ErrorCode.INVALID_REQUEST, "기존 장소나 새 핀 중 하나를 골라 주세요");
            }
            if (r.pin() != null) {
                it.setPlaceName(r.pin().title().strip());
                it.setLatitude(r.pin().lat());
                it.setLongitude(r.pin().lng());
            } else {
                if (r.attractionNo() <= 0) throw new ApiException(ErrorCode.PLACE_NOT_FOUND);
                it.setAttractionNo(r.attractionNo());
            }
            it.setStartAtUtc(toUtc(r.startAt(), zone));
            it.setEndAtUtc(toUtc(r.endAt(), zone));
            it.setTimeZone(plan.getTimeZone());
            it.setActivityType(r.activityType() == null ? null : r.activityType().name());
            it.setCost(r.cost() == null ? 0 : r.cost());
            it.setCostKnown(Boolean.TRUE.equals(r.costKnown()));
            it.setPublicItem(Boolean.TRUE.equals(r.isPublic()));
            it.setMemo(blankToNull(r.memo()));
            items.add(it);
        }

        // 시작 시각 순으로 줄 세우면, 바로 앞 항목과만 비교해도 겹침을 다 찾을 수 있다.
        List<PlanItem> sorted = items.stream().sorted(Comparator.comparing(PlanItem::getStartAtUtc)).toList();
        for (int i = 1; i < sorted.size(); i++) {
            if (sorted.get(i).getStartAtUtc().isBefore(sorted.get(i - 1).getEndAtUtc())) {
                throw new ApiException(ErrorCode.PLAN_ITEM_TIME_OVERLAP);
            }
        }
        return items;
    }

    /**
     * 여행지로 시간대를 정하고 나라 코드를 돌려준다.
     * 해외는 도시의 time_zone, 국내는 Asia/Seoul. 요청이 보낸 시간대는 믿지 않는다.
     */
    private String applyRegion(Plan plan) {
        if (plan.getCityId() == null) {
            plan.setTimeZone(DOMESTIC_TIME_ZONE);
            return DOMESTIC_COUNTRY;
        }
        CityRow city = planDao.findCity(plan.getCityId());
        if (city == null) throw new ApiException(ErrorCode.PLACE_NOT_FOUND);
        plan.setTimeZone(city.getTimeZone());
        return city.getCountryCode();
    }

    /** 장소가 실제로 있고, 일정과 같은 나라인지 본다. */
    private void savePlaces(Plan plan, List<PlanItem> items, String countryCode) {
        List<PlanItem> pins = items.stream().filter(it -> it.getAttractionNo() == 0).toList();
        if (!pins.isEmpty()) planDao.insertPins(pins, plan, countryCode);
        Set<Integer> nos = new HashSet<>();
        items.forEach(it -> nos.add(it.getAttractionNo()));
        if (nos.isEmpty()) return;
        if (planDao.findExistingAttractionNos(nos, plan.getMemberId()).size() != nos.size()) {
            throw new ApiException(ErrorCode.PLACE_NOT_FOUND);
        }
        if (planDao.countAttractionsOutside(nos, countryCode) > 0) {
            throw new ApiException(ErrorCode.PLAN_PLACE_REGION_MISMATCH);
        }
    }

    /** 모집글이 붙은 일정은 여행지와 통화를 바꾸면 매칭·비용 뜻이 달라져서 막는다. */
    static boolean regionOrCurrencyChanged(Plan saved, Plan now) {
        return !Objects.equals(saved.getCityId(), now.getCityId())
                || !Objects.equals(saved.getAreaCode(), now.getAreaCode())
                || !Objects.equals(saved.getSiGunGuCode(), now.getSiGunGuCode())
                || !Objects.equals(saved.getCurrency(), now.getCurrency());
    }

    /** 동행 요청에 들어간 항목은 메모와 순서 말고는 바꿀 수 없다. */
    static boolean changedCore(PlanItem old, PlanItem now) {
        return old.getAttractionNo() != now.getAttractionNo()
                || !Objects.equals(old.getStartAtUtc(), now.getStartAtUtc())
                || !Objects.equals(old.getEndAtUtc(), now.getEndAtUtc())
                || old.getCost() != now.getCost()
                || old.isCostKnown() != now.isCostKnown()
                || !Objects.equals(old.getActivityType(), now.getActivityType())
                || old.isPublicItem() != now.isPublicItem();
    }

    private PlanResponse toResponse(Plan plan) {
        ZoneId zone = ZoneId.of(plan.getTimeZone());
        List<PlanItemResponse> items = planDao.findItems(plan.getId()).stream()
                .map(it -> new PlanItemResponse(it.getId(), it.getDayNo(), it.getSeq(), it.getAttractionNo(),
                        it.getPlaceName(), it.getImageUrl(), it.getLatitude(), it.getLongitude(),
                        toLocal(it.getStartAtUtc(), zone), toLocal(it.getEndAtUtc(), zone), it.getActivityType(),
                        it.getCost(), it.isCostKnown(), it.isPublicItem(), it.isOpen(), it.isLocked(), it.getMemo()))
                .toList();
        return new PlanResponse(plan.getId(), plan.getTitle(), plan.getCityId(), plan.getCountryCode(), plan.getAreaCode(),
                plan.getSiGunGuCode(), plan.getStartDate(), plan.getEndDate(), plan.getTimeZone(), plan.getCurrency(),
                plan.getMemo(), plan.getVersion(), plan.getPostId(),
                utcText(plan.getCreatedAtUtc()), items);
    }

    private static PlanSummaryResponse toSummary(PlanSummaryRow row) {
        return new PlanSummaryResponse(row.getId(), row.getTitle(), row.getCityId(), row.getAreaCode(),
                row.getStartDate(), row.getEndDate(), row.getItemCount(), row.getPostId(),
                utcText(row.getCreatedAtUtc()));
    }

    /** 생성 시각 같은 시점은 ISO-8601 UTC(Z)로 내린다 (컨벤션 8.4). 예: 2026-12-21T07:40:00Z */
    static String utcText(LocalDateTime utc) {
        return utc == null ? null : utc.toInstant(ZoneOffset.UTC).toString();
    }

    static LocalDateTime toUtc(LocalDateTime local, ZoneId zone) {
        return local.atZone(zone).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }

    static LocalDateTime toLocal(LocalDateTime utc, ZoneId zone) {
        return utc == null ? null : utc.atOffset(ZoneOffset.UTC).atZoneSameInstant(zone).toLocalDateTime();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    /**
     * 일정 줄을 잠근다. 모집글·동행 요청처럼 같은 일정을 고치는 다른 기능이 쓴다.
     * 회원 줄도 잠글 때는 회원 줄(id 작은 순) → 일정 줄 순서를 지킨다. 트랜잭션 안에서 부른다.
     */
    public void lockPlan(int planId) {
        planDao.lockPlan(planId);
    }
}
