<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, EditPen, Delete, Document } from '@element-plus/icons-vue'
import SiteHeader from '@/components/SiteHeader.vue'
import SiteFooter from '@/components/SiteFooter.vue'
import { getMyPosts, deletePost } from '@/api/post'
import type { PostResponse } from '@/api/types'
import { getApiErrorMessage } from '@/utils/errors'

const rows = ref<PostResponse[]>([])
const page = ref(1)
const total = ref(0)
const busy = ref(false)
const error = ref('')
const labels: Record<string, string> = {
  DRAFT: '草稿', PENDING_REVIEW: '审核中', PUBLISHED: '已发布', ARCHIVED: '已归档'
}
const load = async (next = page.value): Promise<void> => {
  busy.value = true
  error.value = ''
  try {
    const { data } = await getMyPosts(next - 1)
    if (next > 1 && next > data.totalPages) return await load(Math.max(1, data.totalPages))
    page.value = next
    total.value = data.totalElements
    rows.value = data.content
  } catch (e) {
    error.value = getApiErrorMessage(e, '无法读取文章列表，请稍后重试')
  } finally {
    busy.value = false
  }
}
const remove = async (article: PostResponse) => {
  try {
    await ElMessageBox.confirm('将永久删除《' + article.title + '》及关联评论和点赞。', '确认删除文章', {
      confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning'
    })
    busy.value = true
    await deletePost(article.id)
    ElMessage.success('文章已删除')
    await load()
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') ElMessage.error(getApiErrorMessage(e, '删除失败'))
  } finally {
    busy.value = false
  }
}
onMounted(() => load())
</script>

<template>
  <SiteHeader />
  <main>
    <header>
      <div><small>创作中心</small><h1>我的文章</h1></div>
      <RouterLink class="new" to="/write"><el-icon><Plus /></el-icon>写文章</RouterLink>
    </header>
    <div v-if="error" role="alert" class="empty">{{ error }} <el-button @click="load()">重试</el-button></div>
    <el-skeleton v-else-if="busy" :rows="6" animated />
    <div v-else-if="!rows.length" class="empty">
      <el-icon :size="36"><Document /></el-icon><h2>写下你的第一篇文章</h2>
      <p>草稿不会出现在公开列表中。提交后，管理员审核通过才会公开。</p>
      <RouterLink to="/write">开始创作 →</RouterLink>
    </div>
    <section v-else aria-label="文章列表">
      <p class="meta">共 {{ total }} 篇 · 按最近修改排序</p>
      <article v-for="item in rows" :key="item.id">
        <div class="copy">
          <div class="meta">
            <el-tag size="small" effect="light" :type="item.moderationStatus === 'REJECTED' ? 'danger' : item.status === 'PUBLISHED' ? 'success' : item.status === 'PENDING_REVIEW' ? 'warning' : 'info'">
              {{ item.moderationStatus === 'REJECTED' ? '待修改' : labels[item.status] }}
            </el-tag>
            {{ new Date(item.updatedAt).toLocaleString('zh-CN', { hour12: false }) }}
          </div>
          <h2><RouterLink :to="item.status === 'PUBLISHED' ? '/post/' + item.id : '/write?id=' + item.id">{{ item.title }}</RouterLink></h2>
          <p v-if="item.moderationStatus === 'REJECTED'" class="feedback">退回原因 · {{ item.moderationResult }}</p>
          <p v-else-if="item.status === 'PUBLISHED'">{{ item.viewCount }} 阅读 · {{ item.likeCount }} 赞 · {{ item.commentCount }} 评论</p>
          <p v-else>{{ item.tags.map(t => t.name).join(' / ') || '未设置标签' }}</p>
        </div>
        <div class="actions">
          <RouterLink :to="{ path: '/write', query: { id: item.id } }"><el-icon><EditPen /></el-icon>编辑</RouterLink>
          <el-button text type="danger" :icon="Delete" @click="remove(item)">删除</el-button>
        </div>
      </article>
      <el-pagination v-if="total > 10" :current-page="page" :total="total" :page-size="10" layout="prev, pager, next" @current-change="load" />
    </section>
  </main>
  <SiteFooter />
</template>

<style scoped>
main { width: min(920px, 92%); min-height: 70vh; margin: 0 auto; padding: 44px 0; }
header, article, .actions, .meta, .new, .actions a { display: flex; align-items: center; gap: 12px; }
header, article { justify-content: space-between; padding: 0 0 20px; border-bottom: 2px solid var(--color-text); }
small, a { color: var(--color-brand); font-weight: 600; text-decoration: none; }
h1, h2 { font-family: var(--font-serif); margin: 6px 0; }
h2 { font-size: 21px; }
h2 a { color: var(--color-text); }
h2 a:hover { color: var(--color-brand); }
.new { border-radius: 7px; padding: 10px 17px; color: white; background: var(--color-brand); }
article { border-bottom: 1px solid var(--color-border); padding: 23px 0; }
.copy { min-width: 0; overflow-wrap: anywhere; }
.meta, p { color: var(--color-text-secondary); font-size: 13px; }
.feedback { color: var(--color-danger); }
.actions { white-space: nowrap; font-size: 14px; }
.empty { padding: 72px 12px; text-align: center; }
.el-pagination, .el-skeleton { margin-top: 24px; }
@media (max-width: 600px) { article { flex-direction: column; align-items: start; } main { padding-top: 24px; } }
</style>
