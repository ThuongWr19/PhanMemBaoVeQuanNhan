import { api } from './client'

export interface AppVersionItem {
  id: number
  versionCode: number
  versionName: string
  releaseNote: string | null
  mandatory: boolean
  publishedAt: string | null
  fileUrl: string
}

export const appVersionApi = {
  list: () =>
    api.get<AppVersionItem[]>('/api/admin/app-versions').then((r) => r.data),
  upload: (form: FormData) =>
    api
      .post('/api/admin/app-versions', form, {
        headers: { 'Content-Type': 'multipart/form-data' },
      })
      .then((r) => r.data),
}