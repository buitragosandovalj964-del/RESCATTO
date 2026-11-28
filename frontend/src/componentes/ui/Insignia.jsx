const VARIANTES = {
  verde: 'bg-hoja-100 text-bosque-800',
  naranja: 'bg-naranja-100 text-naranja-700',
  arena: 'bg-arena-100 text-tinta',
  oscura: 'bg-bosque-900 text-white',
  roja: 'bg-peligro-suave text-peligro',
};

/** Etiqueta pequeña de estado o dato. Siempre lleva texto (no se comunica solo con color). */
export default function Insignia({ variante = 'verde', icono: Icono, children, className = '' }) {
  return (
    <span
      className={`inline-flex items-center gap-1 rounded-full px-2.5 py-1 text-xs font-extrabold ${VARIANTES[variante]} ${className}`}
    >
      {Icono && <Icono className="size-3.5" aria-hidden="true" />}
      {children}
    </span>
  );
}
