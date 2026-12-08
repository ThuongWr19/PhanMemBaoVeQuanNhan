interface Props {
  page: number
  totalPages: number
  totalElements?: number
  onPageChange: (page: number) => void
}

export default function Pagination({ page, totalPages, totalElements, onPageChange }: Props) {
  if (totalPages <= 1) return null

  return (
    <div className="flex items-center justify-between gap-3 flex-wrap mt-4">
      <div className="text-sm text-slate-500">
        {typeof totalElements === 'number' && (
          <span>Tổng: {totalElements} bản ghi · </span>
        )}
        Trang {page + 1}/{totalPages}
      </div>

      <div className="flex items-center gap-2">
        <button
          className="px-3 py-1.5 text-sm border rounded-lg disabled:opacity-40"
          disabled={page <= 0}
          onClick={() => onPageChange(page - 1)}
        >
          Trước
        </button>

        <button
          className="px-3 py-1.5 text-sm border rounded-lg disabled:opacity-40"
          disabled={page >= totalPages - 1}
          onClick={() => onPageChange(page + 1)}
        >
          Sau
        </button>
      </div>
    </div>
  )
}