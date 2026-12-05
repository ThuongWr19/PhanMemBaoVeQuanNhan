import { type InputHTMLAttributes, forwardRef } from 'react'
import { cn } from '../../lib/cn'

interface Props extends InputHTMLAttributes<HTMLInputElement> {
  label?: string
  error?: string
}

const Input = forwardRef<HTMLInputElement, Props>(
  ({ label, error, className, id, ...rest }, ref) => {
    const inputId = id || `input-${label?.replace(/\s+/g, '-').toLowerCase() || 'f'}`
    return (
      <div className="w-full">
        {label && (
          <label htmlFor={inputId} className="block text-sm font-medium text-slate-700 mb-1.5">
            {label}
          </label>
        )}
        <input
          ref={ref}
          id={inputId}
          {...rest}
          className={cn(
            'w-full px-3 py-2 text-sm border rounded-lg bg-white',
            'focus:outline-none focus:ring-2 focus:ring-emerald-500 focus:border-emerald-500',
            error ? 'border-red-400' : 'border-slate-300',
            className
          )}
        />
        {error && <p className="mt-1 text-xs text-red-600">{error}</p>}
      </div>
    )
  }
)
Input.displayName = 'Input'
export default Input