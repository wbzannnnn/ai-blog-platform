<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { Check, Close, View, Warning } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getPendingPosts, approvePost, rejectPost } from '../../api/admin'
import type { PostResponse } from '../../api/types'
import { renderMarkdown } from '@/utils/markdown'

import { getApiErrorMessage } from '@/utils/errors'
const busy = ref(false)
const loading = ref(false)
const loadError = ref('')
const posts = ref<PostResponse[]>([])
const totalElements = ref(0)
const currentPage = ref(0)
const showDialog = ref(false)
const showRejectDialog = ref(false)
const viewPost = ref<PostResponse | null>(null)
const rejectReason = ref('')
const detailHtml = computed(() => renderMarkdown(viewPost.value?.content ?? '').html)

const loadPosts = async (page = 0): Promise<void> => {
  loading.value = true
  loadError.value = ''
  try {
    const response = await getPendingPosts(page)
    if (response.code === 200) {
      if (!response.data.content.length && page > 0) {
        currentPage.value = page - 1
        return await loadPosts(page - 1)
      }
      posts.value = response.data.content
      totalElements.value = response.data.totalElements
    }
  } catch (error) {
    loadError.value = getApiErrorMessage(error, '加载待审核文章失败')
  } finally {
    loading.value = false
  }
}

const handleView = (post: PostResponse) => {
  viewPost.value = post
  showDialog.value = true
}

const review = async (post: PostResponse, approved: boolean) => {
  if (busy.value) return
  busy.value = true
  try {
    if (approved) {
      await ElMessageBox.confirm('通过后文章将对所有读者公开。', '确认发布', { confirmButtonText: '确认发布', cancelButtonText: '取消' })
      await approvePost(post.id, post.updatedAt)
    } else {
      await rejectPost(post.id, post.updatedAt, rejectReason.value.trim())
    }
    ElMessage.success(approved ? '已发布' : '已退回作者修改')
    showRejectDialog.value = false
    showDialog.value = false
    await loadPosts(currentPage.value)
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(getApiErrorMessage(error, '操作失败，请刷新重试'))
      await loadPosts(currentPage.value)
    }
  } finally {
    busy.value = false
  }
}

const openRejectDialog = (post: PostResponse) => {
  viewPost.value = post
  rejectReason.value = ''
  showDialog.value = false
  showRejectDialog.value = true
}

const handlePageChange = (page: number) => {
  currentPage.value = page - 1
  loadPosts(page - 1)
}

const formatDate = (timestamp: number) => {
  return new Date(timestamp).toLocaleString('zh-CN')
}

onMounted(() => {
  loadPosts()
})
</script>

<template>
  <div class="pending-posts">
    <div class="page-header">
      <h2 class="page-title">待审核文章</h2>
      <p class="page-subtitle">核对正文和 AI 预审意见后，再决定发布或退回作者。</p>
    </div>

    <el-card class="content-card">
      <div class="card-header">
        <div class="pending-count">
          <el-icon class="warning-icon"><Warning /></el-icon>
          <span>共 <strong>{{ totalElements }}</strong> 篇文章待审核</span>
        </div>
      </div>

      <el-alert v-if="loadError" type="error" :title="loadError" :closable="false"><el-button @click="loadPosts(currentPage)">重试</el-button></el-alert>
      <el-table v-else v-loading="loading || busy" :data="posts" empty-text="目前没有待审核文章" class="data-table">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="title" label="标题" min-width="260">
          <template #default="scope">
            <span class="title-cell">{{ scope.row.title }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="author.nickname" label="作者" width="120">
          <template #default="scope">
            <el-tag size="small">{{ scope.row.author.nickname }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="isAiGenerated" label="AI生成" width="100">
          <template #default="scope">
            <el-tag v-if="scope.row.isAiGenerated" type="warning" size="small">是</el-tag>
            <span v-else class="no-tag">否</span>
          </template>
        </el-table-column>
        <el-table-column prop="updatedAt" label="提交时间" width="180">
          <template #default="scope">
            {{ formatDate(scope.row.updatedAt) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="260">
          <template #default="scope">
            <el-button size="small" @click="handleView(scope.row as unknown as PostResponse)">
              <View /> 查看
            </el-button>
            <el-button size="small" type="success" @click="review(scope.row, true)">
              <Check /> 通过
            </el-button>
            <el-button size="small" type="danger" @click="openRejectDialog(scope.row as unknown as PostResponse)">
              <Close /> 拒绝
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrapper">
        <el-pagination
          :current-page="currentPage + 1"
          :page-size="10"
          :total="totalElements"
          layout="prev, pager, next"
          @current-change="handlePageChange"
          class="pagination"
        />
      </div>
    </el-card>

    <el-dialog v-model="showDialog" title="文章详情" width="min(92vw, 800px)">
      <div v-if="viewPost" class="post-detail">
        <h3>{{ viewPost.title }}</h3>
        <div class="post-meta">
          <el-tag size="small">作者：{{ viewPost.author.nickname }}</el-tag>
          <el-tag v-if="viewPost.isAiGenerated" type="warning" size="small">AI生成</el-tag>
        </div>
        <div class="post-tags">
          <el-tag v-for="tag in viewPost.tags" :key="tag.id" type="info">{{ tag.name }}</el-tag>
        </div>
        <el-alert v-if="viewPost.moderationResult" :title="viewPost.moderationResult" type="info" :closable="false" />
        <div class="post-summary">{{ viewPost.summary }}</div>
        <div class="post-content" v-html="detailHtml"></div>
      </div>
      <template #footer>
        <el-button @click="showDialog = false">关闭</el-button>
        <el-button type="success" @click="viewPost && review(viewPost, true)">
          <Check /> 通过审核
        </el-button>
        <el-button type="danger" @click="openRejectDialog(viewPost!)">
          <Close /> 拒绝
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="showRejectDialog" title="拒绝文章" width="min(92vw, 500px)">
      <el-form label-width="80px" class="form">
        <el-form-item label="拒绝原因">
          <el-input 
            v-model="rejectReason" 
            type="textarea" 
            :rows="4" 
            maxlength="500" placeholder="作者会在「我的文章」看到退回原因"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showRejectDialog = false">取消</el-button>
        <el-button type="danger" :loading="busy" @click="viewPost && review(viewPost, false)" :disabled="!rejectReason.trim() || busy">
          <Close /> 确认拒绝
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.pending-posts {
  padding: 0;
}

.page-header {
  margin-bottom: 24px;
}

.page-title {
  font-size: 24px;
  font-weight: bold;
  color: var(--color-text);
  margin: 0 0 8px 0;
}

.page-subtitle {
  font-size: 14px;
  color: var(--color-text-secondary);
  margin: 0;
}

.content-card {
  border-radius: 12px;
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding-bottom: 16px;
  border-bottom: 1px solid var(--color-border);
  margin-bottom: 16px;
}

.pending-count {
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--color-warning);
  font-size: 14px;
}

.warning-icon {
  font-size: 18px;
}

.data-table {
  width: 100%;
}

.title-cell {
  color: var(--color-text);
  font-weight: 500;
}

.title-cell:hover {
  color: var(--color-brand);
}

.no-tag {
  color: var(--color-text-tertiary);
  font-size: 13px;
}

.pagination-wrapper {
  display: flex;
  justify-content: center;
  padding-top: 16px;
  border-top: 1px solid var(--color-border);
}

.post-detail {
  padding: 16px 0;
}

.post-detail h3 {
  font-size: 20px;
  font-weight: bold;
  color: var(--color-text);
  margin: 0 0 16px 0;
}

.post-meta {
  display: flex;
  gap: 12px;
  margin-bottom: 16px;
}

.post-tags {
  display: flex;
  gap: 8px;
  margin-bottom: 16px;
}

.post-summary {
  padding: 16px;
  background-color: var(--color-surface-subtle);
  border-radius: 8px;
  color: var(--color-text-secondary);
  margin-bottom: 16px;
  line-height: 1.6;
}

.post-content {
  line-height: 1.8;
  color: var(--color-text);
  max-height: 400px;
  overflow-y: auto;
}

.form {
  padding: 16px 0;
}

:deep(.el-table) {
  border: none;
}

:deep(.el-table th) {
  background-color: var(--color-surface-subtle);
  color: var(--color-text-secondary);
  font-weight: 500;
  padding: 12px 16px;
}

:deep(.el-table td) {
  padding: 12px 16px;
}

:deep(.el-table tr:hover) {
  background-color: var(--color-surface-subtle);
}

:deep(.el-table::before) {
  display: none;
}
</style>
