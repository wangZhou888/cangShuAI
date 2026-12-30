package com.cangshu.system.service.impl;

import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.AuditUtils;
import com.cangshu.common.utils.QueryUtils;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.system.domain.SysPost;
import com.cangshu.system.domain.SysUserPost;
import com.cangshu.system.domain.table.SysPostTableDef;
import com.cangshu.system.domain.table.SysUserPostTableDef;
import com.cangshu.system.mapper.SysPostMapper;
import com.cangshu.system.mapper.SysUserPostMapper;
import com.cangshu.system.service.ISysPostService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 岗位业务实现。
 */
@Service
public class SysPostServiceImpl implements ISysPostService {

    @Autowired
    private SysPostMapper postMapper;

    @Autowired
    private SysUserPostMapper userPostMapper;

    @Override
    public Page<SysPost> selectPostPage(SysPost post, PageQuery pageQuery) {
        QueryWrapper query = buildQuery(post);
        QueryUtils.applyOrderBy(query, pageQuery, SysPostTableDef.SYS_POST.POST_SORT, true);
        return postMapper.paginate(pageQuery.page(), query);
    }

    @Override
    public List<SysPost> selectPostList(SysPost post) {
        return postMapper.selectListByQuery(
                buildQuery(post).orderBy(SysPostTableDef.SYS_POST.POST_SORT, true));
    }

    @Override
    public List<SysPost> selectPostAll() {
        return postMapper.selectListByQuery(
                QueryWrapper.create().orderBy(SysPostTableDef.SYS_POST.POST_SORT, true));
    }

    @Override
    public SysPost selectPostById(Long postId) {
        return postMapper.selectOneById(postId);
    }

    @Override
    public List<SysPost> selectPostListByUserId(Long userId) {
        SysUserPostTableDef userPost = SysUserPostTableDef.SYS_USER_POST;
        SysPostTableDef post = SysPostTableDef.SYS_POST;
        return postMapper.selectListByQuery(
                QueryWrapper.create()
                        .where(post.POST_ID.in(QueryWrapper.create()
                                .select(userPost.POST_ID)
                                .from(userPost)
                                .where(userPost.USER_ID.eq(userId))))
                        .orderBy(post.POST_SORT, true));
    }

    @Override
    public boolean insertPost(SysPost post) {
        if (!checkPostNameUnique(post)) {
            throw new ServiceException("新增岗位'" + post.getPostName() + "'失败，岗位名称已存在");
        }
        if (!checkPostCodeUnique(post)) {
            throw new ServiceException("新增岗位'" + post.getPostName() + "'失败，岗位编码已存在");
        }
        AuditUtils.fillCreate(post);
        return postMapper.insertSelective(post) > 0;
    }

    @Override
    public boolean updatePost(SysPost post) {
        if (!checkPostNameUnique(post)) {
            throw new ServiceException("修改岗位'" + post.getPostName() + "'失败，岗位名称已存在");
        }
        if (!checkPostCodeUnique(post)) {
            throw new ServiceException("修改岗位'" + post.getPostName() + "'失败，岗位编码已存在");
        }
        AuditUtils.fillUpdate(post);
        return postMapper.update(post, true) > 0;
    }

    @Override
    public boolean deletePostByIds(Long[] postIds) {
        for (Long postId : postIds) {
            if (countUserPostById(postId) > 0) {
                SysPost post = postMapper.selectOneById(postId);
                String name = post != null ? post.getPostName() : String.valueOf(postId);
                throw new ServiceException("岗位'" + name + "'已分配给用户，不能删除");
            }
        }
        postMapper.deleteBatchByIds(java.util.Arrays.asList(postIds));
        return true;
    }

    @Override
    public boolean checkPostNameUnique(SysPost post) {
        SysPostTableDef table = SysPostTableDef.SYS_POST;
        QueryWrapper query = QueryWrapper.create().where(table.POST_NAME.eq(post.getPostName()));
        if (post.getPostId() != null) {
            query.and(table.POST_ID.ne(post.getPostId()));
        }
        return postMapper.selectCountByQuery(query) == 0;
    }

    @Override
    public boolean checkPostCodeUnique(SysPost post) {
        SysPostTableDef table = SysPostTableDef.SYS_POST;
        QueryWrapper query = QueryWrapper.create().where(table.POST_CODE.eq(post.getPostCode()));
        if (post.getPostId() != null) {
            query.and(table.POST_ID.ne(post.getPostId()));
        }
        return postMapper.selectCountByQuery(query) == 0;
    }

    @Override
    public int countUserPostById(Long postId) {
        long count = userPostMapper.selectCountByQuery(
                QueryWrapper.create().where(SysUserPostTableDef.SYS_USER_POST.POST_ID.eq(postId)));
        return (int) count;
    }

    private QueryWrapper buildQuery(SysPost post) {
        SysPostTableDef table = SysPostTableDef.SYS_POST;
        QueryWrapper query = QueryWrapper.create()
                .where(table.POST_CODE.like(post.getPostCode()).when(StringUtils.isNotBlank(post.getPostCode())))
                .and(table.POST_NAME.like(post.getPostName()).when(StringUtils.isNotBlank(post.getPostName())))
                .and(table.STATUS.eq(post.getStatus()).when(StringUtils.isNotBlank(post.getStatus())));
        QueryUtils.applyDateRange(query, table.CREATE_TIME, post.getParams());
        return query;
    }
}