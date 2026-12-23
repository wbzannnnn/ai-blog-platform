import DOMPurify from 'dompurify'
import { marked } from 'marked'

export interface TocEntry {
  id: string
  text: string
  level: 2 | 3
}

export interface RenderedMarkdown {
  html: string
  toc: TocEntry[]
}

marked.setOptions({ breaks: true, gfm: true })

export const renderMarkdown = (source: string): RenderedMarkdown => {
  const clean = DOMPurify.sanitize(marked(source) as string, {
    ALLOWED_TAGS: ['p', 'br', 'hr', 'blockquote', 'strong', 'em', 'del', 'code', 'pre', 'a', 'img',
      'h1', 'h2', 'h3', 'h4', 'h5', 'h6', 'ol', 'ul', 'li', 'table', 'thead', 'tbody', 'tr', 'th', 'td', 'sup', 'sub'],
    ALLOWED_ATTR: ['href', 'src', 'alt', 'title', 'start', 'colspan', 'rowspan'],
    ALLOW_DATA_ATTR: false,
    ALLOW_ARIA_ATTR: false
  })
  const documentNode = new DOMParser().parseFromString(clean, 'text/html')
  documentNode.body.querySelectorAll('a').forEach(link => {
    link.rel = 'noopener noreferrer'
  })
  documentNode.body.querySelectorAll('img').forEach(img => {
    img.loading = 'lazy'
    img.referrerPolicy = 'no-referrer'
  })

  const toc: TocEntry[] = []
  const usedIds = new Set<string>()
  documentNode.body.querySelectorAll<HTMLHeadingElement>('h2, h3').forEach((heading, index) => {
    const level = Number(heading.tagName.slice(1)) as 2 | 3
    const text = heading.textContent?.trim() || `章节 ${index + 1}`
    const base = text.toLowerCase().replace(/[^\p{L}\p{N}]+/gu, '-').replace(/^-|-$/g, '') || `section-${index + 1}`
    let id = base
    let suffix = 2
    while (usedIds.has(id)) {
      id = `${base}-${suffix}`
      suffix += 1
    }
    usedIds.add(id)
    heading.id = id
    toc.push({ id, text, level })
  })

  return { html: documentNode.body.innerHTML, toc }
}
