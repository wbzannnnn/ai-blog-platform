package com.aiblog.service.impl;

import com.aiblog.entity.Tags;
import com.aiblog.mapper.TagsMapper;
import com.aiblog.service.TagsService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @since 2026-06-08
 */
@Service
public class TagsServiceImpl extends ServiceImpl<TagsMapper, Tags> implements TagsService {

}
