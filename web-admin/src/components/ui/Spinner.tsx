import { cn } from '../../lib/cn'

export default function Spinner({
  size = 'md',
  className,
}: {
  size?: 'sm' | 'md' | 'lg'
  className?: string
}) {
  const sizes = { sm: 'h-4 w-4', md: 'h-6 w-6', lg: 'h-10 w-10' }
  return (
    <div
      className={cn(
        'inline-block animate-spin rounded-full border-2 border-slate-300 border-t-emerald-600',
        sizes[size],
        className
      )}
    />
  )
}