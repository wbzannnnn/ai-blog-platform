import axios from './axios'
import type { AiGenerateRequest, ApiResponse } from './types'

export const generateArticle = async (data: AiGenerateRequest): Promise<ApiResponse<{ content: string, summary: string, tags: string[] }>> => {
  return axios.post('/ai/generate', data, { timeout: 375000 })
}

export const generateSummary = async (content: string): Promise<ApiResponse<string>> => {
  return axios.post('/ai/summarize', { content })
}

export const generateTags = async (content: string): Promise<ApiResponse<string[]>> => {
  return axios.post('/ai/tags', { content })
}
