package com.ssafy.mapmates.dao;

import java.util.Collection;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.mapmates.dto.comment.CommentRow;

/** 모집글 댓글(mate_post_comments). SQL 은 resources/mapper/CommentMapper.xml 에 있다. */
@Mapper
public interface CommentDao {
    /**
     * 댓글(답글 아님) 한 쪽. 오래된 순. 지운 댓글은 살아 있는 답글이 있을 때만 준다.
     * viewerId 가 있으면 차단 관계인 회원의 댓글은 뺀다.
     */
    List<CommentRow> findTopLevel(@Param("postId") int postId, @Param("viewerId") Integer viewerId,
            @Param("size") int size, @Param("offset") int offset);

    long countTopLevel(@Param("postId") int postId, @Param("viewerId") Integer viewerId);

    /** 여러 댓글의 답글을 한 번에 읽는다 (N+1 방지). 오래된 순. 지운 답글도 준다. */
    List<CommentRow> findReplies(@Param("parentIds") Collection<Integer> parentIds, @Param("viewerId") Integer viewerId);

    /** 댓글 하나. 없으면 null. */
    CommentRow findById(@Param("id") int id);

    /** 넣은 뒤 row.id 에 새 ID 를 채운다. */
    int insert(CommentRow row);

    /** 지운 시각만 채운다. 답글은 그대로 남는다 (D36). */
    int softDelete(@Param("id") int id);
}
