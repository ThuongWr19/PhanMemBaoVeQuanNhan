import { type ReactNode } from 'react'
import { cn } from '../../lib/cn'

type Color = 'gray' | 'green' | 'red' | 'orange' | 'blue'

export default function Badge({ color = 'gray', children }: { color?: Color; children: ReactNode }) {
  const colors = {
    gray: 'bg-slate-100 text-slate-700 border-slate-200',
    green: 'bg-emerald-50 text-emerald-700 border-emerald-200',
    red: 'bg-red-50 text-red-700 border-red-200',
    orange: 'bg-orange-50 text-orange-700 border-orange-200',
    blue: 'bg-blue-50 text-blue-700 border-blue-200',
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