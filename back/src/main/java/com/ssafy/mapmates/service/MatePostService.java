package com.ssafy.mapmates.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.common.PageResponse;
import com.ssafy.mapmates.common.PageResponse.Paging;
import com.ssafy.mapmates.dao.MatePostDao;
import com.ssafy.mapmates.dto.member.Member;
import com.ssafy.mapmates.dto.member.MemberSummaryResponse;
import com.ssafy.mapmates.dto.plan.Plan;
import com.ssafy.mapmates.dto.plan.PlanItem;
import com.ssafy.mapmates.dto.post.MatePost;
import com.ssafy.mapmates.dto.post.MatePostCardResponse;
import com.ssafy.mapmates.dto.post.MatePostDetailResponse;
import com.ssafy.mapmates.dto.post.MatePostDetailResponse.HostView;
import com.ssafy.mapmates.dto.post.MatePostDetailResponse.MyApplication;
import com.ssafy.mapmates.dto.post.MatePostDetailResponse.RouteItem;
import com.ssafy.mapmates.dto.post.MatePostIdResponse;
import com.ssafy.mapmates.dto.post.MatePostRequest;
import com.ssafy.mapmates.dto.post.MatePostSearch;
import com.ssafy.mapmates.dto.post.MyApplicationRow;
import com.ssafy.mapmates.dto.post.PostItemRow;
import com.ssafy.mapmates.dto.post.RegionCountsResponse;

import com.ssafy.mapmates.event.PlanItemsChangedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import tools.jackson.databind.ObjectMapper;

/**
 * 동행 모집글 C1~C6. 모집글은 내 일정 하나에 하나만 만든다.
 * 일정 항목 가운데 보여 줄 것(is_public)과 함께할 사람을 받는 것(is_open)을 고른다 (D45).
 */
@Service
@RequiredArgsConstructor
public class MatePostService {
    static final String OPEN = "OPEN";
    static final String CLOSED = "CLOSED";
    private static final int MAX_KEYWORD = 50;
    static final String DEFAULT_COVER_IMAGE = "/images/post/default.png";
    private static final Set<String> STATUSES = Set.of(OPEN, CLOSED, "ENDED");
    private static final Set<String> SORTS = Set.of("NEW", "DEADLINE", "START_DATE");
    private static final int REGION_DEFAULT_SIZE = 5;
    private static final int REGION_MAX_SIZE = 20;

    private final MatePostDao matePostDao;
    private final PlanService planService;
    private final MemberService memberService;
    private final ObjectMapper json;

    // ---------------------------------------------------------------------
    // C1 목록 · C2 상세
    // ---------------------------------------------------------------------

    /** C1 모집글 목록. 로그인했으면 차단 관계인 회원의 글은 뺀다. */
    @Transactional(readOnly = true)
    public PageResponse<MatePostCardResponse> search(MatePostSearch raw, Integer viewerId, Integer page, Integer size) {
        MatePostSearch q = normalize(raw, viewerId);
        Paging paging = Paging.of(page, size);
        List<MatePost> posts = matePostDao.search(q, paging.size(), paging.offset());
        Map<Integer, List<PostItemRow>> items = publicItems(posts.stream().map(MatePost::getId).toList());
        List<MatePostCardResponse> cards = posts.stream()
                .map(p -> toCard(p, items.getOrDefault(p.getId(), List.of())))
                .toList();
        return PageResponse.of(cards, paging, matePostDao.count(q));
    }

    /** C2 모집글 상세. 누구나 본다. 차단 관계면 403. */
    @Transactional(readOnly = true)
    public MatePostDetailResponse get(int postId, Integer viewerId) {
        MatePost p = requireVisiblePost(postId, viewerId);
        boolean mine = viewerId != null && viewerId == p.getMemberId();
        ZoneId zone = ZoneId.of(p.getTimeZone());
        List<PostItemRow> rows = publicItems(List.of(postId)).getOrDefault(postId, List.of());
        List<RouteItem> route = rows.stream()
                .map(r -> new RouteItem(r.getPlanItemId(), r.getDayNo(), r.getSeq(), r.getPlaceName(), image(r.getImageUrl()),
                        r.getLatitude(), r.getLongitude(), PlanService.toLocal(r.getStartAtUtc(), zone),
                        PlanService.toLocal(r.getEndAtUtc(), zone), r.getCost(), r.isCostKnown(), r.isOpen(),
                        r.getMaxMates(), r.getMateCount()))
                .toList();

        MyApplication myApplication = viewerId == null || mine ? null : myApplication(postId, viewerId);
        HostView hostView = !mine ? null : new HostView(p.getPlanId(), p.getPreferredGender(), p.getMaxBudgetKrw(),
                p.getSoftPreferences(), p.getOpenChatUrl(), PlanService.toLocal(p.getDeadlineAtUtc(), zone));
        return new MatePostDetailResponse(p.getId(), p.getTitle(), p.getStatus(), p.getContent(), p.getCategory(),
                p.getPurpose(), p.getCityName(), p.getTimeZone(), cover(rows), PlanService.utcText(p.getDeadlineAtUtc()),
                p.getCapacity(), p.getCommentCount(), mine, host(p), route, myApplication, hostView);
    }

    // ---------------------------------------------------------------------
    // C3 올리기 · C4 수정
    // ---------------------------------------------------------------------

    /** C3 모집글 올리기 */
    @Transactional
    public MatePostIdResponse create(int memberId, MatePostRequest req) {
        // 수정(C4)과 같은 순서로 회원 줄 → 일정 줄을 잠가, 같은 일정의 수정(B4)과 겹치지 않게 한다
        matePostDao.lockMember(memberId);
        planService.lockPlan(req.planId());
        if (memberService.getMe(memberId).travelProfile() == null) throw new ApiException(ErrorCode.TRAVEL_PROFILE_REQUIRED);
        Plan plan = planService.requireOwnedPlan(memberId, req.planId());
        if (matePostDao.findIdByPlanId(plan.getId()) != null) throw new ApiException(ErrorCode.POST_ALREADY_EXISTS);

        Set<Integer> publicIds = new LinkedHashSet<>(req.publicPlanItemIds());
        Set<Integer> openIds = new LinkedHashSet<>(req.openPlanItemIds());
        checkItems(plan, publicIds, openIds, Set.of());

        MatePost post = toPost(req, plan, null);
        post.setMemberId(memberId);
        try {
            matePostDao.insert(post);
        } catch (DuplicateKeyException e) {
            // 같은 일정으로 두 번 눌러 동시에 들어온 경우 (plan_id UNIQUE)
            throw new ApiException(ErrorCode.POST_ALREADY_EXISTS);
        }
        matePostDao.updateItemVisibility(plan.getId(), publicIds, openIds);
        applyMaxMates(plan.getId(), openIds, req.maxMates());
        return new MatePostIdResponse(post.getId(), OPEN);
    }

    /** C4 모집글 수정. 진행 중 요청에 들어간 일정은 공개를 끌 수 없고, 확정된 일정은 다시 열지 않는다. */
    @Transactional
    public MatePostIdResponse update(int memberId, int postId, MatePostRequest req) {
        lockForHostChange(memberId, postId);
        MatePost saved = findOwnedPost(memberId, postId);
        if ("ENDED".equals(saved.getStatus())) throw new ApiException(ErrorCode.POST_CLOSED);
        if (saved.getPlanId() != req.planId()) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "모집글의 일정은 바꿀 수 없어요");
        }
        Plan plan = planService.requireOwnedPlan(memberId, saved.getPlanId());

        Set<Integer> publicIds = new LinkedHashSet<>(req.publicPlanItemIds());
        Set<Integer> openIds = new LinkedHashSet<>(req.openPlanItemIds());
        Set<Integer> inUse = new HashSet<>(matePostDao.findItemIdsInActiveApplications(postId));
        // 정원이 찬 일정은 openPlanItemIds 에 있어도 다시 열지 않는다. 그래서 동행이 다 찬 글도 제목 등을 고칠 수 있다.
        checkItems(plan, publicIds, openIds, inUse);
        if (!publicIds.containsAll(inUse)) throw new ApiException(ErrorCode.POST_ITEM_IN_USE);

        // 이미 확정된 인원보다 적게는 줄일 수 없다
        Map<Integer, Integer> max = req.maxMates() == null ? Map.of() : req.maxMates();
        for (PostItemRow row : matePostDao.findPublicItems(List.of(postId))) {
            Integer wanted = max.get(row.getPlanItemId());
            if (wanted != null && wanted < row.getMateCount()) throw new ApiException(ErrorCode.POST_ITEM_IN_USE);
        }

        MatePost post = toPost(req, plan, saved.getDeadlineAtUtc());
        post.setId(postId);
        if (matePostDao.update(post) == 0) throw new ApiException(ErrorCode.POST_CLOSED);
        matePostDao.updateItemVisibility(plan.getId(), publicIds, openIds);
        applyMaxMates(plan.getId(), openIds, req.maxMates());
        matePostDao.expirePendingOnClosedItems(postId);
        matePostDao.closeIfNoOpenItems(postId);
        matePostDao.reopenIfOpenItems(postId);
        return new MatePostIdResponse(postId, findPost(postId).getStatus());
    }

    // ---------------------------------------------------------------------
    // C5 모집 종료 · C6 삭제
    // ---------------------------------------------------------------------

    /** C5 모집 종료. 확정 동행은 그대로 두고, 대기 요청은 만료한다. */
    @Transactional
    public MatePostIdResponse close(int memberId, int postId) {
        lockForHostChange(memberId, postId);
        findOwnedPost(memberId, postId);
        if (matePostDao.closeIfOpen(postId) == 0) throw new ApiException(ErrorCode.POST_CLOSED);
        matePostDao.expirePendingApplications(postId);
        return new MatePostIdResponse(postId, CLOSED);
    }

    /**
     * C6 모집글 삭제. 요청을 받은 글은 기록을 남겨야 해서 지우지 않는다.
     * 댓글과 추천 기록(match_results)은 글과 함께 지우고, 일정의 공개 표시를 끈다.
     */
    @Transactional
    public void delete(int memberId, int postId) {
        lockForHostChange(memberId, postId);
        MatePost post = findOwnedPost(memberId, postId);
        if (matePostDao.countApplications(postId) > 0) throw new ApiException(ErrorCode.POST_HAS_APPLICATIONS);
        if (matePostDao.existsReportedComment(postId)) throw new ApiException(ErrorCode.POST_HAS_REPORTED_COMMENTS);
        matePostDao.deleteReplies(postId);
        matePostDao.deleteComments(postId);
        matePostDao.deleteMatchResults(postId);
        matePostDao.delete(postId);
        matePostDao.clearItemVisibility(post.getPlanId());
    }

    /**
     * 일정 수정(B4) 뒤 모집글 상태를 맞춘다. B4 와 같은 트랜잭션에서 바로 실행된다.
     * 열린 일정이 하나도 안 남았으면 자동 마감(FULL)으로 닫는다. 지운 항목에는 요청 기록이 없고(B4 가 막음),
     * 진행 중 요청에 들어간 항목은 비공개로 못 바꾸므로(B4 가 막음) 만료할 요청은 없다.
     */
    @EventListener
    public void onPlanItemsChanged(PlanItemsChangedEvent event) {
        Integer postId = matePostDao.findIdByPlanId(event.planId());
        if (postId != null) matePostDao.closeIfNoOpenItems(postId);
    }

    // ---------------------------------------------------------------------
    // C13 지역별 모집 수 · 모집 자동 마감 배치
    // ---------------------------------------------------------------------

    /** C13 지역별 모집 수. 목록(C1)의 모집 중 글과 같은 기준으로 센다. 로그인했으면 차단 관계인 회원의 글은 뺀다. */
    @Transactional(readOnly = true)
    public RegionCountsResponse regionCounts(Integer viewerId, Integer size) {
        int limit = size == null || size < 1 ? REGION_DEFAULT_SIZE : Math.min(size, REGION_MAX_SIZE);
        return new RegionCountsResponse(matePostDao.countOpenByRegion(viewerId, limit));
    }

    /**
     * 모집 자동 마감 (UC19). 마감이 지난 모집 중 글은 CLOSED, 공개 일정이 모두 끝난 글은 ENDED 로 바꾼다.
     * 닫히는 글의 대기 요청은 모집 종료(C5)처럼 만료한다. 조건부 UPDATE 라 여러 번 돌아도 결과가 같다.
     */
    @Transactional
    public AutoCloseResult autoClose() {
        int expired = matePostDao.expirePendingOfDeadlinePassed() + matePostDao.expirePendingOfFinished();
        int closed = matePostDao.closeDeadlinePassed();
        int ended = matePostDao.endFinished();
        return new AutoCloseResult(closed, ended, expired);
    }

    public record AutoCloseResult(int closed, int ended, int expiredApplications) {
    }

    // ---------------------------------------------------------------------
    // 검증과 변환
    // ---------------------------------------------------------------------

    /**
     * 남이 볼 수 있는 모집글인지 본다. 상세(C2)와 댓글(C10·C11)이 같이 쓴다.
     * 정지·탈퇴한 회원의 글은 본인 말고는 404, 차단 관계면 403 이다.
     */
    MatePost requireVisiblePost(int postId, Integer viewerId) {
        MatePost p = findPost(postId);
        boolean mine = viewerId != null && viewerId == p.getMemberId();
        if (!mine && !Member.ACTIVE.equals(p.getHostAccountStatus())) throw new ApiException(ErrorCode.POST_NOT_FOUND);
        if (viewerId != null && !mine && matePostDao.existsBlockBetween(viewerId, p.getMemberId())) {
            throw new ApiException(ErrorCode.BLOCKED_RELATION);
        }
        return p;
    }

    private MatePost findPost(int postId) {
        MatePost post = matePostDao.findById(postId);
        if (post == null) throw new ApiException(ErrorCode.POST_NOT_FOUND);
        return post;
    }

    private MatePost findOwnedPost(int memberId, int postId) {
        MatePost post = findPost(postId);
        if (post.getMemberId() != memberId) throw new ApiException(ErrorCode.FORBIDDEN);
        return post;
    }

    /**
     * 수정·종료·삭제 전에 모집자 회원 줄 → 일정 줄 순서로 잠근다.
     * 수락(D4)은 회원 줄을, 요청(D1)과 일정 수정(B4)은 일정 줄을 잡아서 그동안 끼어들지 못한다.
     * 잠금보다 먼저 일반 SELECT 를 하면 그 시점 스냅숏을 보게 되므로, 반드시 맨 처음에 부른다.
     * 남의 글이면 내 회원 줄만 잠기고 뒤에서 403 이 난다.
     */
    private void lockForHostChange(int memberId, int postId) {
        matePostDao.lockMember(memberId);
        matePostDao.lockPlanOfPost(postId);
    }

    /**
     * 고른 일정이 이 일정의 항목인지, 함께할 일정이 보여 줄 일정 안에 있는지,
     * 아직 시작하지 않았는지 본다. 진행 중 요청(대기·수락)에 들어간 일정(inUse)은 지난 일정이어도 그대로 둘 수 있다.
     */
    private void checkItems(Plan plan, Set<Integer> publicIds, Set<Integer> openIds, Set<Integer> inUse) {
        Map<Integer, PlanItem> items = new LinkedHashMap<>();
        planService.items(plan.getId()).forEach(it -> items.put(it.getId(), it));
        if (!items.keySet().containsAll(publicIds)) throw new ApiException(ErrorCode.PLAN_ITEM_NOT_FOUND);
        if (!publicIds.containsAll(openIds)) throw new ApiException(ErrorCode.POST_ITEM_INVALID);

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        for (Integer id : publicIds) {
            PlanItem it = items.get(id);
            boolean started = it.getStartAtUtc() == null || !it.getStartAtUtc().isAfter(now);
            if (started && !inUse.contains(id)) throw new ApiException(ErrorCode.POST_ITEM_PAST);
        }
    }

    /**
     * 요청을 mate_posts 한 줄로 바꾼다. 마감은 여행지 현지 시각으로 받아 UTC 로 저장한다.
     * 이미 저장된 마감(savedDeadline)을 그대로 보내면 지났어도 받는다. 마감이 지난 글도 제목 등은 고칠 수 있다.
     */
    private MatePost toPost(MatePostRequest req, Plan plan, LocalDateTime savedDeadline) {
        MatePost post = new MatePost();
        post.setPlanId(plan.getId());
        post.setTitle(req.title().trim());
        post.setContent(blankToNull(req.content()));
        post.setCategory(req.category().name());
        post.setPurpose(req.purpose() == null ? null : req.purpose().name());
        post.setPreferredGender(req.preferredGender() == null ? null : req.preferredGender().name());
        post.setMaxBudgetKrw(req.maxBudgetKrw());
        post.setSoftPreferences(req.softPreferences() == null ? null : json.writeValueAsString(req.softPreferences()));
        post.setOpenChatUrl(blankToNull(req.openChatUrl()));
        if (req.deadlineAt() != null) {
            LocalDateTime deadline = PlanService.toUtc(req.deadlineAt(), ZoneId.of(plan.getTimeZone()));
            if (!deadline.equals(savedDeadline) && !deadline.isAfter(LocalDateTime.now(ZoneOffset.UTC))) throw new ApiException(ErrorCode.POST_DEADLINE_INVALID);
            post.setDeadlineAtUtc(deadline);
        }
        return post;
    }

    /** 함께할 일정의 최대 인원을 저장하고, 이미 찬 일정은 닫는다. 보내지 않은 일정은 저장된 값(기본 1명)을 둔다. */
    private void applyMaxMates(int planId, Set<Integer> openIds, Map<Integer, Integer> maxMates) {
        if (maxMates != null) {
            openIds.forEach(id -> {
                Integer max = maxMates.get(id);
                if (max != null) matePostDao.updateMaxMates(planId, id, max);
            });
        }
        matePostDao.closeFullItems(planId);
    }

    /** 목록 조건을 검사하고 기본값을 채운다. */
    static MatePostSearch normalize(MatePostSearch q, Integer viewerId) {
        String status = upper(q.status()) == null ? OPEN : upper(q.status());
        if (!STATUSES.contains(status)) throw new ApiException(ErrorCode.INVALID_REQUEST, "모집 상태 값을 확인해 주세요");
        String sort = upper(q.sort()) == null ? "NEW" : upper(q.sort());
        if (!SORTS.contains(sort)) throw new ApiException(ErrorCode.INVALID_REQUEST, "정렬 값을 확인해 주세요");
        if (q.startDate() != null && q.endDate() != null && q.endDate().isBefore(q.startDate())) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "끝 날짜는 시작 날짜와 같거나 뒤여야 해요");
        }
        if (q.keyword() != null && q.keyword().length() > MAX_KEYWORD) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "검색어는 " + MAX_KEYWORD + "자까지 쓸 수 있어요");
        }
        boolean anyBound = q.swLat() != null || q.swLng() != null || q.neLat() != null || q.neLng() != null;
        boolean allBound = q.swLat() != null && q.swLng() != null && q.neLat() != null && q.neLng() != null;
        if (anyBound && !allBound) throw new ApiException(ErrorCode.INVALID_REQUEST, "지도 범위는 네 값을 모두 보내 주세요");
        return new MatePostSearch(upper(q.countryCode()), q.cityId(), q.areaCode(), q.siGunGuCode(), q.startDate(),
                q.endDate(), q.partialAvailable(), upper(q.gender()), q.excludeClosingSoon(), upper(q.purpose()),
                q.maxBudgetKrw(), upper(q.category()), status, sort, q.swLat(), q.swLng(), q.neLat(), q.neLng(), keyword(q.keyword()), viewerId);
    }

    private Map<Integer, List<PostItemRow>> publicItems(List<Integer> postIds) {
        Map<Integer, List<PostItemRow>> byPost = new LinkedHashMap<>();
        if (postIds.isEmpty()) return byPost;
        for (PostItemRow row : matePostDao.findPublicItems(postIds)) {
            byPost.computeIfAbsent(row.getPostId(), k -> new ArrayList<>()).add(row);
        }
        return byPost;
    }

    private MatePostCardResponse toCard(MatePost p, List<PostItemRow> items) {
        ZoneId zone = ZoneId.of(p.getTimeZone());
        List<String> dates = items.stream()
                .map(it -> PlanService.toLocal(it.getStartAtUtc(), zone))
                .filter(t -> t != null)
                .map(LocalDateTime::toLocalDate).map(LocalDate::toString)
                .distinct().toList();
        int openCount = (int) items.stream().filter(PostItemRow::isOpen).count();
        // 예산 필터·매칭과 같은 기준: 비용을 모르는 일정이 하나라도 있으면 예상 비용도 모른다 (null → 화면 "비용 미정")
        boolean costUnknown = items.stream().anyMatch(it -> !it.isCostKnown());
        Integer cost = "KRW".equals(p.getCurrency()) && !costUnknown ? items.stream().mapToInt(PostItemRow::getCost).sum() : null;
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        boolean closingSoon = OPEN.equals(p.getStatus()) && p.getDeadlineAtUtc() != null
                && p.getDeadlineAtUtc().isAfter(now) && !p.getDeadlineAtUtc().isAfter(now.plusHours(24));
        PostItemRow first = items.isEmpty() ? null : items.get(0);
        return new MatePostCardResponse(p.getId(), p.getTitle(), p.getStatus(), p.getCityName(), dates, p.getPurpose(),
                p.getCategory(), cost, items.size(), openCount, OPEN.equals(p.getStatus()) && openCount >= 2,
                PlanService.utcText(p.getDeadlineAtUtc()), closingSoon, p.getCommentCount(), cover(items),
                first == null ? null : first.getLatitude(), first == null ? null : first.getLongitude(), host(p));
    }

    private MyApplication myApplication(int postId, int viewerId) {
        List<MyApplicationRow> rows = matePostDao.findMyLatestApplication(postId, viewerId);
        if (rows.isEmpty()) return null;
        List<Integer> itemIds = rows.stream().map(MyApplicationRow::getPlanItemId).filter(id -> id != null).toList();
        return new MyApplication(rows.get(0).getApplicationId(), rows.get(0).getStatus(), itemIds);
    }

    /** 공개 일정 가운데 사진이 있는 첫 장소의 사진. 없으면 기본 그림 (D35). */
    static String cover(List<PostItemRow> items) {
        return items.stream().map(PostItemRow::getImageUrl).map(MatePostService::image)
                .filter(url -> url != null).findFirst().orElse(DEFAULT_COVER_IMAGE);
    }

    private static MemberSummaryResponse host(MatePost p) {
        if (Member.WITHDRAWN.equals(p.getHostAccountStatus())) return MemberSummaryResponse.withdrawnMember();
        return new MemberSummaryResponse(p.getMemberId(), p.getHostNickname(),
                MemberMapping.profileImageUrl(p.getHostProfileImageKey()), p.getHostGrade(), false);
    }

    private static String image(String url) {
        return url == null || url.isBlank() ? null : url;
    }

    /** 띄어쓰기를 지운 검색어. 남는 글자가 없으면 조건을 걸지 않는다. */
    private static String keyword(String s) {
        return s == null ? null : blankToNull(s.replaceAll("\\s", ""));
    }

    private static String upper(String s) {
        return s == null || s.isBlank() ? null : s.trim().toUpperCase(Locale.ROOT);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
