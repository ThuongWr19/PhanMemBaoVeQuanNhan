import { type HTMLAttributes, type ReactNode } from 'react'
import { cn } from '../../lib/cn'

interface Props extends HTMLAttributes<HTMLDivElement> {
  title?: string
  extra?: ReactNode
  children: ReactNode
  className?: string
}

export default function Card({ title, extra, children, className, ...rest }: Props) {
  return (
    <div {...rest} className={cn('bg-white rounded-xl border border-slate-200', className)}>
      {(title || extra) && (
        <div className="px-4 sm:px-5 py-3 sm:py-4 border-b border-slate-200 flex items-center justify-between gap-3 flex-wrap">
          {title && <h2 className="text-base font-semibold text-slate-900">{title}</h2>}
          {extra}
        </div>
      )}
      <div className="p-4 sm:p-5">{children}</div>
    </div>
  )
}