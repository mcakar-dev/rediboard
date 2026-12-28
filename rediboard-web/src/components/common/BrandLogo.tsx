export interface BrandLogoProps {
  className?: string
}

export function BrandLogo({ className = 'h-6 w-6' }: BrandLogoProps) {
  return (
    <svg
      xmlns="http://www.w3.org/2000/svg"
      viewBox="0 0 32 32"
      fill="none"
      aria-hidden="true"
      className={className}
    >
      <rect width="32" height="32" rx="8" fill="#dc2626" />
      <path d="M16 7.5 25 12l-9 4.5L7 12l9-4.5Z" fill="#ffffff" />
      <path
        d="M7 16.25 16 20.75l9-4.5"
        stroke="#fecaca"
        strokeWidth="2.2"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <path
        d="M7 20.5 16 25l9-4.5"
        stroke="#fee2e2"
        strokeWidth="2.2"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  )
}
