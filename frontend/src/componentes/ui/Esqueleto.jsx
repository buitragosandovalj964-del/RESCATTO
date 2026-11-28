/** Bloque de carga genérico. Reserva espacio para evitar saltos de diseño. */
export function Esqueleto({ className = '' }) {
  return <div className={`esqueleto ${className}`} aria-hidden="true" />;
}

/** Esqueleto con la forma de una tarjeta de publicación. */
export function EsqueletoTarjeta() {
  return (
    <div className="overflow-hidden rounded-tarjeta bg-white shadow-suave" aria-hidden="true">
      <Esqueleto className="aspect-[4/3] w-full rounded-none" />
      <div className="space-y-3 p-4">
        <Esqueleto className="h-5 w-3/4" />
        <Esqueleto className="h-4 w-1/2" />
        <div className="flex justify-between pt-1">
          <Esqueleto className="h-6 w-20" />
          <Esqueleto className="h-5 w-24" />
        </div>
      </div>
    </div>
  );
}
