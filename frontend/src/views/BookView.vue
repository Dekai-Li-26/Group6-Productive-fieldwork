<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http, { errorMessage } from '../api/http'

const loading = ref(false)
const books = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(5)

const query = reactive({
  name: '',
  status: '',
  publishDateRange: [],
  createTimeRange: [],
})

const dialogVisible = ref(false)
const dialogMode = ref('add')
const saving = ref(false)

function emptyForm() {
  return {
    id: null,
    name: '',
    author: '',
    price: undefined,
    isbn: '',
    publisher: '',
    publishDate: '',
    categoryId: undefined,
    stock: 0,
    status: 1,
  }
}
const form = reactive(emptyForm())

function buildParams() {
  const params = {
    page: page.value,
    size: size.value,
  }
  if (query.name.trim()) {
    params.name = query.name.trim()
  }
  if (query.status !== '' && query.status !== null && query.status !== undefined) {
    params.status = query.status
  }
  if (query.publishDateRange && query.publishDateRange.length === 2) {
    params.publishDateStart = query.publishDateRange[0]
    params.publishDateEnd = query.publishDateRange[1]
  }
  if (query.createTimeRange && query.createTimeRange.length === 2) {
    params.createTimeStart = query.createTimeRange[0]
    params.createTimeEnd = query.createTimeRange[1]
  }
  return params
}

async function load() {
  loading.value = true
  try {
    const { data } = await http.get('/api/books', { params: buildParams() })
    const result = data.data
    books.value = result.records
    total.value = result.total
    // 删除最后一页的最后一条后，后端返回的 pages 可能变小
    if (result.pages > 0 && result.current > result.pages) {
      page.value = result.pages
      loading.value = false
      await load()
      return
    }
    page.value = result.current
    size.value = result.size
  } catch (e) {
    ElMessage.error(errorMessage(e, '加载图书失败'))
  } finally {
    loading.value = false
  }
}

function search() {
  // 重新查询时回到第一页
  page.value = 1
  load()
}

function reset() {
  query.name = ''
  query.status = ''
  query.publishDateRange = []
  query.createTimeRange = []
  page.value = 1
  load()
}

function handleCurrentChange(newPage) {
  // 切换页码时保留查询条件
  page.value = newPage
  load()
}

function handleSizeChange(newSize) {
  size.value = newSize
  page.value = 1
  load()
}

function openDialog(mode, row) {
  dialogMode.value = mode
  if (mode === 'edit' && row) {
    Object.assign(form, {
      id: row.id,
      name: row.name ?? '',
      author: row.author ?? '',
      price: row.price === null || row.price === undefined ? undefined : Number(row.price),
      isbn: row.isbn ?? '',
      publisher: row.publisher ?? '',
      publishDate: row.publishDate ?? '',
      categoryId: row.categoryId === null || row.categoryId === undefined ? undefined : Number(row.categoryId),
      stock: row.stock ?? 0,
      status: row.status ?? 1,
    })
  } else {
    Object.assign(form, emptyForm())
  }
  dialogVisible.value = true
}

async function submitForm() {
  if (saving.value) {
    return
  }
  if (!form.name.trim()) {
    ElMessage.warning('请输入书名')
    return
  }
  if (!form.author.trim()) {
    ElMessage.warning('请输入作者')
    return
  }
  if (form.price === undefined || form.price === null || Number(form.price) <= 0) {
    ElMessage.warning('价格必须大于 0')
    return
  }
  if (form.stock === undefined || form.stock === null || Number(form.stock) < 0) {
    ElMessage.warning('库存不能小于 0')
    return
  }

  const payload = {
    name: form.name.trim(),
    author: form.author.trim(),
    price: Number(form.price),
    isbn: form.isbn?.trim() || null,
    publisher: form.publisher?.trim() || null,
    publishDate: form.publishDate || null,
    categoryId: form.categoryId === undefined || form.categoryId === null ? null : Number(form.categoryId),
    stock: Number(form.stock),
    status: Number(form.status),
  }

  saving.value = true
  try {
    if (dialogMode.value === 'add') {
      await http.post('/api/books', payload)
      ElMessage.success('新增成功')
      dialogVisible.value = false
      page.value = 1
      await load()
    } else {
      await http.put(`/api/books/${form.id}`, payload)
      ElMessage.success('修改成功')
      dialogVisible.value = false
      await load()
    }
  } catch (e) {
    ElMessage.error(errorMessage(e, '保存失败'))
  } finally {
    saving.value = false
  }
}

async function removeBook(row) {
  try {
    await ElMessageBox.confirm(`确定删除《${row.name}》吗？`, '删除确认', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  try {
    const { data } = await http.delete(`/api/books/${row.id}`)
    if (data.code === 200) {
      ElMessage.success('删除成功')
      if (books.value.length === 1 && page.value > 1) {
        page.value -= 1
      }
      await load()
    }
  } catch (e) {
    ElMessage.error(errorMessage(e, '删除失败'))
  }
}

onMounted(load)
</script>

<template>
  <section class="book-page">
    <div class="line">
      <h1>图书管理</h1>
      <div class="line-tools">
        <small>共 {{ total }} 本</small>
        <el-button type="primary" @click="openDialog('add')">新增图书</el-button>
      </div>
    </div>

    <div class="panel">
      <el-form :inline="true" class="search-form" @submit.prevent="search">
        <el-form-item label="名称">
          <el-input
            v-model="query.name"
            placeholder="图书名称"
            clearable
            style="width: 170px"
            @keyup.enter="search"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 110px">
            <el-option label="上架" :value="1" />
            <el-option label="下架" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item label="出版日期">
          <el-date-picker
            v-model="query.publishDateRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            style="width: 240px"
          />
        </el-form-item>
        <el-form-item label="创建时间">
          <el-date-picker
            v-model="query.createTimeRange"
            type="datetimerange"
            value-format="YYYY-MM-DD HH:mm:ss"
            range-separator="至"
            start-placeholder="开始时间"
            end-placeholder="结束时间"
            style="width: 350px"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table v-loading="loading" :data="books" stripe class="book-table" empty-text="暂无图书">
        <el-table-column prop="id" label="ID" width="55" />
        <el-table-column prop="name" label="名称" min-width="130" show-overflow-tooltip />
        <el-table-column prop="author" label="作者" width="75" show-overflow-tooltip />
        <el-table-column label="价格" width="80">
          <template #default="{ row }">¥{{ Number(row.price).toFixed(2) }}</template>
        </el-table-column>
        <el-table-column prop="publisher" label="出版社" min-width="110" show-overflow-tooltip />
        <el-table-column prop="publishDate" label="出版日期" width="100" />
        <el-table-column prop="stock" label="库存" width="65" />
        <el-table-column label="状态" width="75">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '上架' : '下架' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="150" />
        <el-table-column label="操作" width="105" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDialog('edit', row)">编辑</el-button>
            <el-button link type="danger" @click="removeBook(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrap">
        <el-pagination
          :current-page="page"
          :page-size="size"
          :page-sizes="[5, 10, 20]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @current-change="handleCurrentChange"
          @size-change="handleSizeChange"
        />
      </div>
    </div>

    <el-dialog
      v-model="dialogVisible"
      :title="dialogMode === 'add' ? '新增图书' : '编辑图书'"
      width="620px"
      destroy-on-close
    >
      <el-form :model="form" label-width="90px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="书名" required>
              <el-input v-model="form.name" maxlength="200" placeholder="请输入书名" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="作者" required>
              <el-input v-model="form.author" maxlength="100" placeholder="请输入作者" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="价格" required>
              <el-input-number
                v-model="form.price"
                :min="0.01"
                :precision="2"
                :step="1"
                controls-position="right"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="库存">
              <el-input-number
                v-model="form.stock"
                :min="0"
                :precision="0"
                controls-position="right"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-select v-model="form.status" style="width: 100%">
                <el-option label="上架" :value="1" />
                <el-option label="下架" :value="0" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="出版日期">
              <el-date-picker
                v-model="form.publishDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="选择日期"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="ISBN">
              <el-input v-model="form.isbn" maxlength="20" placeholder="选填" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="出版社">
              <el-input v-model="form.publisher" maxlength="100" placeholder="选填" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="分类ID">
              <el-input-number
                v-model="form.categoryId"
                :min="0"
                :precision="0"
                controls-position="right"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>
  </section>
</template>

<style scoped>
.book-page {
  margin-top: 0;
}
.line-tools {
  display: flex;
  align-items: center;
  gap: 14px;
}
.panel {
  background: white;
  border: 1px solid #d5e0dc;
  border-radius: 12px;
  padding: 18px 20px 16px;
  margin: 16px 0;
}
.search-form {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 8px;
  align-items: center;
}
.search-form :deep(.el-form-item) {
  margin-bottom: 10px;
  margin-right: 8px;
}
.book-table {
  width: 100%;
}
.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
@media (max-width: 700px) {
  .line-tools {
    flex-wrap: wrap;
  }
  .pagination-wrap {
    justify-content: flex-start;
    overflow-x: auto;
  }
}
</style>
