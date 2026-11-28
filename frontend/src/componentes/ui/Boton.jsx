import { Loader2 } from 'lucide-react';
import { Link } from 'react-router-dom';

const VARIANTES = {
  primario: 'bg-bosque-700 text-white hover:bg-bosque-800 active:bg-bosque-900 shadow-suave',
  acento: 'bg-naranja-600 text-white hover:bg-naranja-700 active:bg-naranja-700 shadow-suave',
  suave: 'bg-hoja-100 text-bosque-800 hover:bg-hoja-200',
  borde: 'border-2 border-bosque-700 text-bosque-700 hover:bg-hoja-50',
  fantasma: 'text-bosque-700 hover:bg-hoja-100',
  peligro: 'bg-peligro text-white hover:bg-red-800',
};

const TAMANOS = {
  sm: 'min-h-10 px-4 text-sm',
  md: 'min-h-12 px-5 text-base',
  lg: 'min-h-14 px-7 text-lg',
};

/**
 * Botón con 6 variantes. Si recibe `to` se comporta como enlace (mismo aspecto).
 * `cargando` lo deshabilita y muestra un spinner: evita envíos dobles (objetivo táctil mínimo 44px).
 */
export default function Boton({
  variante = 'primario',
  tamano = 'md',
  cargando = false,
  icono: Icono,
  to,
  className = '',
  children,
  disabled,
  type = 'button',
  ...resto
}) {
  const clases = [
    'inline-flex items-center justify-center gap-2 rounded-control font-extrabold',
    'transition-colors duration-200 select-none disabled:opacity-55 disabled:shadow-none',
    VARIANTES[variante],
    TAMANOS[tamano],
    className,
  ].join(' ');

  const contenido = (
    <>
      {cargando ? <Loader2 className="size-5 animate-spin" aria-hidden="true" /> : Icono && <Icono className="size-5" aria-hidden="true" />}
      {children}
    </>
  );

  if (to) {
    return (
      <Link to={to} className={clases} {...resto}>
        {contenido}
      </Link>
    );
  }
  return (
    <button type={type} className={clases} disabled={disabled || cargando} aria-busy={cargando || undefined} {...resto}>
      {contenido}
    </button>
  );
}
