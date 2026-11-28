import { Link } from 'react-router-dom';

/** Marca de RESCATTO: hoja dentro de un sello verde + nombre en la tipografía de títulos. */
export default function Logo({ claro = false, to = '/', className = '' }) {
  return (
    <Link to={to} className={`inline-flex items-center gap-2.5 ${className}`} aria-label="RESCATTO, ir al inicio">
      <svg viewBox="0 0 64 64" className="size-9" aria-hidden="true">
        <rect width="64" height="64" rx="16" fill={claro ? '#fbf7f0' : '#14352a'} />
        <path d="M32 14c-9 6-14 14-14 22a14 14 0 0 0 28 0c0-8-5-16-14-22Z" fill="#4c9a6a" />
        <path d="M32 24v26M32 36l-7-6M32 42l8-7" stroke={claro ? '#14352a' : '#fbf7f0'} strokeWidth="3" strokeLinecap="round" fill="none" />
        <circle cx="46" cy="18" r="5" fill="#e07a2f" />
      </svg>
      <span className={`font-display text-2xl font-bold tracking-tight ${claro ? 'text-crema' : 'text-bosque-900'}`}>
        RESCATTO
      </span>
    </Link>
  );
}
