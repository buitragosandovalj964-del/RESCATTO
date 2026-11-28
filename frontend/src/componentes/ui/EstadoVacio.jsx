/**
 * Estado vacío con voz de marca: explica qué pasó y ofrece una salida.
 * `ilustracion` es opcional (un <img> o SVG); sin ella se usa el icono.
 */
export default function EstadoVacio({ icono: Icono, ilustracion, titulo, texto, accion, className = '' }) {
  return (
    <div className={`animar-aparecer mx-auto flex max-w-md flex-col items-center px-4 py-14 text-center ${className}`}>
      {ilustracion ? (
        <div className="mb-5 w-44">{ilustracion}</div>
      ) : (
        Icono && (
          <div className="mb-5 grid size-16 place-items-center rounded-full bg-hoja-100 text-bosque-700">
            <Icono className="size-8" aria-hidden="true" />
          </div>
        )
      )}
      <h2 className="text-2xl">{titulo}</h2>
      {texto && <p className="mt-2 text-suave">{texto}</p>}
      {accion && <div className="mt-6">{accion}</div>}
    </div>
  );
}
