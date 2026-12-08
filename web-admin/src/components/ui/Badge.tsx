import { type ReactNode } from 'react'
import { cn } from '../../lib/cn'

export type Color =
  | 'gray'
  | 'green'
  | 'red'
  | 'orange'
  | 'blue'
  | 'olive'
  | 'amber'

export default function Badge({
  color = 'gray',
  children,
}: {
  color?: Color
  children: ReactNode
}) {
  const colors: Record<Color, string> = {
    // Màu cũ giữ tương thích
    gray: 'bg-slate-100 text-slate-700 border-slate-200',
    green: 'bg-olive-50 text-olive-700 border-olive-100',
    red: 'bg-red-50 text-red-700 border-red-200',
    orange: 'bg-amber-50 text-amber-700 border-amber-200',
    blue: 'bg-blue-50 text-blue-700 border-blue-200',

    // Màu mới theo giao diện app
    olive: 'bg-olive-50 text-olive-700 border-olive-100',
    amber: 'bg-amber-50 text-amber-700 border-amber-200',
  }

  return (
    <span
      className={cn(
        'inline-flex items-center px-2 py-0.5 text-xs font-medium rounded-md border whitespace-nowrap',
        colors[color]
      )}
    >
      {children}
    </span>
  )
}