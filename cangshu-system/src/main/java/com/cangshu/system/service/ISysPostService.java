package com.cangshu.system.service;

import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.system.domain.SysPost;
import com.mybatisflex.core.paginate.Page;

import java.util.List;

/**
 * 岗位业务接口。
 */
public interface ISysPostService {

    Page<SysPost> selectPostPage(SysPost post, PageQuery pageQuery);

    /** 全量查询（导出用） */
    List<SysPost> selectPostList(SysPost post);

    List<SysPost> selectPostAll();

    SysPost selectPostById(Long postId);

    /** 用户所属岗位 */
    List<SysPost> selectPostListByUserId(Long userId);

    boolean insertPost(SysPost post);

    boolean updatePost(SysPost post);

    boolean deletePostByIds(Long[] postIds);

    boolean checkPostNameUnique(SysPost post);

    boolean checkPostCodeUnique(SysPost post);

    int countUserPostById(Long postId);
}