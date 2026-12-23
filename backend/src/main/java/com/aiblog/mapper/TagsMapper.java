package com.aiblog.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.aiblog.entity.Tags;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Insert;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @since 2026-06-08
 */
@Mapper
public interface TagsMapper extends BaseMapper<Tags> {
    @Insert("INSERT INTO t_tags(name,created_at) VALUES(#{name},#{time}) ON DUPLICATE KEY UPDATE id=id")
    void ensureTag(@Param("name") String name, @Param("time") long time);

    @Select("SELECT * FROM t_tags WHERE name = #{name}")
    Optional<Tags> findByName(@Param("name") String name);

    @Select("SELECT * FROM t_tags WHERE EXISTS (SELECT 1 FROM t_post_tags pt JOIN t_posts p ON pt.post_id=p.id WHERE pt.tag_id=t_tags.id AND p.status='PUBLISHED') AND name LIKE CONCAT('%', #{keyword}, '%')")
    List<Tags> findByNameContaining(@Param("keyword") String keyword);

    @Select("SELECT t.* FROM t_tags t JOIN t_post_tags pt ON t.id = pt.tag_id JOIN t_posts p ON p.id=pt.post_id AND p.status='PUBLISHED' GROUP BY t.id ORDER BY COUNT(pt.post_id) DESC LIMIT #{limit}")
    List<Tags> findTopByPostCount(@Param("limit") int limit);

    @Select("""
        SELECT t.id as tagId, t.name as tagName,
               COUNT(DISTINCT p.id) as articleCount,
               COALESCE(SUM(p.view_count), 0) as totalViews,
               COALESCE(SUM(p.like_count), 0) as totalLikes,
               COALESCE(SUM(c.total), 0) as totalComments
        FROM t_tags t
        JOIN t_post_tags pt ON t.id = pt.tag_id
        JOIN t_posts p ON pt.post_id = p.id AND p.status = 'PUBLISHED'
        LEFT JOIN (SELECT post_id, COUNT(*) AS total FROM t_comments GROUP BY post_id) c ON c.post_id=p.id
        GROUP BY t.id, t.name
        ORDER BY articleCount DESC, totalViews DESC
    """)
    List<Map<String, Object>> getTagAnalytics();

    @Select("""
        SELECT t.id as tagId, t.name as tagName,
               DATE_FORMAT(TIMESTAMPADD(SECOND, FLOOR(p.updated_at/1000) + 28800, '1970-01-01 00:00:00'), '%Y-%m-%d') as date,
               COUNT(DISTINCT p.id) as articleCount,
               COALESCE(SUM(p.view_count), 0) as viewCount,
               COALESCE(SUM(p.like_count), 0) as likeCount,
               COALESCE(SUM(c.total), 0) as commentCount
        FROM t_tags t
        JOIN t_post_tags pt ON t.id = pt.tag_id
        JOIN t_posts p ON pt.post_id = p.id AND p.status = 'PUBLISHED'
        LEFT JOIN (SELECT post_id, COUNT(*) AS total FROM t_comments GROUP BY post_id) c ON c.post_id=p.id
        GROUP BY t.id, t.name, date
        ORDER BY t.id, date ASC
    """)
    List<Map<String, Object>> getTagDailyMetrics();

    @Select("SELECT COUNT(DISTINCT pt.tag_id) FROM t_post_tags pt JOIN t_posts p ON pt.post_id=p.id WHERE p.status='PUBLISHED'")
    long countAll();

    @Select("SELECT COUNT(*) FROM t_post_tags pt JOIN t_posts p ON pt.post_id=p.id WHERE p.status='PUBLISHED'")
    long countAllPostTagRelations();
}
