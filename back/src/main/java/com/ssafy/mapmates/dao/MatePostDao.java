package com.ssafy.mapmates.dao;

import java.util.Collection;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.mapmates.dto.post.MatePost;
import com.ssafy.mapmates.dto.post.MatePostSearch;
import com.ssafy.mapmates.dto.post.MyApplicationRow;
import com.ssafy.mapmates.dto.post.PostItemRow;
import com.ssafy.mapmates.dto.post.RegionCount;

/** 동행 모집글(mate_posts)과 모집글에 공개한 일정. SQL 은 resources/mapper/MatePostMapper.xml 에 있다. */
@Mapper
public interface MatePostDao {
    /** 목록 (C1). 조건은 MatePostSearch 를 본다. */
    List<MatePost> search(@Param("q") MatePostSearch search, @Param("size") int size, @Param("offset") int offset);

    long count(@Param("q") MatePostSearch search);

    /** 모집글 하나와 일정·작성자 정보. 없으면 null. */
    MatePost findById(@Param("id") int id);

    Integer findIdByPlanId(@Param("planId") int planId);

    /** 여러 모집글의 공개 일정을 한 번에 읽는다 (N+1 방지). 시작 시각 순. */
    List<PostItemRow> findPublicItems(@Param("postIds") Collection<Integer> postIds);

    /** 내가 이 모집글에 보낸 가장 최근 요청과 고른 일정. 요청이 없으면 빈 목록. */
    List<MyApplicationRow> findMyLatestApplication(@Param("postId") int postId, @Param("memberId") int memberId);

    /** 진행 중(PENDING, ACCEPTED) 요청이 고른 일정. 공개를 끄면 안 된다. */
    Integer lockMember(@Param("memberId") int memberId);

    boolean existsReportedComment(@Param("postId") int postId);

    int expirePendingOnClosedItems(@Param("postId") int postId, @Param("accepted") Collection<Integer> accepted);

    Integer lockPlanOfPost(@Param("postId") int postId);

    List<Integer> findItemIdsInActiveApplications(@Param("postId") int postId);

    /** 확정(ACCEPTED)된 요청이 고른 일정. 다시 열면 안 된다. */
    List<Integer> findItemIdsInAcceptedApplications(@Param("postId") int postId);

    boolean existsBlockBetween(@Param("a") int a, @Param("b") int b);

    /** 넣은 뒤 post.id 에 새 ID 를 채운다. */
    int insert(MatePost post);

    int update(MatePost post);

    /** 일정의 공개·모집 표시를 한 번에 맞춘다. keepClosedIds 는 이미 확정돼 닫힌 일정이라 열지 않는다. */
    int updateItemVisibility(@Param("planId") int planId, @Param("publicIds") Collection<Integer> publicIds,
            @Param("openIds") Collection<Integer> openIds, @Param("keepClosedIds") Collection<Integer> keepClosedIds);

    /** 모집글을 지울 때 일정 표시를 모두 끈다. */
    int clearItemVisibility(@Param("planId") int planId);

    /** 열린 일정이 없으면 FULL 로 닫는다. */
    int closeIfNoOpenItems(@Param("id") int id);

    /** FULL 로 닫힌 글에 열린 일정이 다시 생기면 (마감 전이면) OPEN 으로 돌린다. */
    int reopenIfOpenItems(@Param("id") int id);

    /** OPEN 이나 자동 마감(FULL)인 글만 직접 닫는다. 직접 닫은 글은 다시 열리지 않는다. */
    int closeIfOpen(@Param("id") int id);

    /** 대기 중인 요청을 만료한다. */
    int expirePendingApplications(@Param("postId") int postId);

    int countApplications(@Param("postId") int postId);

    /** 답글이 댓글을 가리키므로 답글을 먼저 지운다. */
    int deleteReplies(@Param("postId") int postId);

    int deleteComments(@Param("postId") int postId);

    int deleteMatchResults(@Param("postId") int postId);

    int delete(@Param("id") int id);

    /** 지역별 모집 중 글 수 (C13). 많은 순. */
    List<RegionCount> countOpenByRegion(@Param("viewerId") Integer viewerId, @Param("size") int size);

    /** 마감이 지난 모집 중 글의 대기 요청을 만료한다 (자동 마감 배치). */
    int expirePendingOfDeadlinePassed();

    /** 마감이 지난 모집 중 글을 CLOSED 로 바꾼다. 직접 닫은 글처럼 다시 열리지 않는다. */
    int closeDeadlinePassed();

    /** 공개 일정이 모두 끝난 글의 대기 요청을 만료한다. */
    int expirePendingOfFinished();

    /** 공개 일정이 모두 끝난 OPEN·CLOSED 글을 ENDED 로 바꾼다. */
    int endFinished();
}
