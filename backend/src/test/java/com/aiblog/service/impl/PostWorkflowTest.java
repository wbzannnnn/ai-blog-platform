package com.aiblog.service.impl;

import com.aiblog.dto.request.PostCreateRequest;
import com.aiblog.entity.Posts;
import com.aiblog.entity.Users;
import com.aiblog.enums.Status;
import com.aiblog.enums.ModerationStatus;
import com.aiblog.exception.BusinessException;
import com.aiblog.mapper.*;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PostWorkflowTest {
    final PostsMapper posts = mock(PostsMapper.class);
    final UsersMapper users = mock(UsersMapper.class);
    final AiService ai = mock(AiService.class);
    final TransactionTemplate tx = mock(TransactionTemplate.class);
    final PostServiceImpl service = new PostServiceImpl(posts, mock(TagsMapper.class),
            mock(CommentsMapper.class), users, ai, tx);
    final Users writer = Users.builder().id(1L).email("private@example.org").build();

    @Test
    void malformedAndAmbiguousAnswersNeverPass() {
        for (String answer : List.of("not json", "{}", "{\"approved\":\"true\",\"reason\":\"ok\"}",
                "{\"approved\":true}", "null", "{\"approved\":true,\"reason\":\"ok\"} garbage")) {
            assertFalse(AiService.parseModerationResult(answer).approved());
        }
        assertTrue(AiService.parseModerationResult("{\"approved\":true,\"reason\":\"ok\"}").approved());
    }

    @Test
    void evenLegacyPublishWithPositiveAiNeedsManualReview() {
        when(tx.execute(any())).thenAnswer(call -> ((TransactionCallback<?>) call.getArgument(0)).doInTransaction(null));
        when(ai.moderateContent(anyString())).thenReturn(new AiService.ModerationResult(true, "ok"));
        when(users.selectById(1L)).thenReturn(writer);
        var request = new PostCreateRequest();
        request.setTitle("我的文章");
        request.setContent("正文");
        request.setStatus(Status.PUBLISHED);
        var result = service.createPost(writer, request);
        assertEquals(Status.PENDING_REVIEW, result.getStatus());
        assertEquals(ModerationStatus.PENDING, result.getModerationStatus());
        assertNull(result.getAuthor().getEmail());
    }

    @Test
    void oldReviewCannotOverwriteNewerContentOrACompletedReview() {
        var row = Posts.builder().id(2L).authorId(1L).status(Status.PENDING_REVIEW).updatedAt(8L).build();
        when(posts.lockPost(2L)).thenReturn(row);
        assertEquals(409, assertThrows(BusinessException.class, () -> service.review(2L,7L,true,null)).getCode());
        var returned = service.review(2L,8L,false,"请补上出处");
        assertEquals(Status.DRAFT, returned.getStatus());
        assertEquals("请补上出处", returned.getModerationResult());
        assertThrows(BusinessException.class, () -> service.review(2L, returned.getUpdatedAt(), true, null));
    }

    @Test
    void noPublicOrCrossAccountAccessToDrafts() {
        when(posts.selectById(9L)).thenReturn(Posts.builder().id(9L).authorId(2L).build());
        assertEquals(404, assertThrows(BusinessException.class, () -> service.getForEdit(9L,writer)).getCode());
        assertEquals(404, assertThrows(BusinessException.class, () -> service.getPostById(9L)).getCode());
        verifyNoInteractions(users);
    }

    @Test
    void invalidPaginationDoesNotQueryStorage() {
        assertThrows(BusinessException.class, () -> service.getPublishedPosts(-1, 10));
        assertThrows(BusinessException.class, () -> service.getPublishedPosts(0, 0));
        assertThrows(BusinessException.class, () -> service.getPendingPosts(0, 101));
        verifyNoInteractions(posts);
    }
}
