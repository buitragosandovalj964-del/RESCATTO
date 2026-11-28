/**
 * Indicador numérico (stat tile): cifra grande, etiqueta y una nota que explica cómo se calcula.
 * Una cifra aislada no necesita gráfico: el número ES el mensaje. Los textos usan los tokens de texto,
 * nunca el color de una serie.
 */
export default function TarjetaIndicador({ etiqueta, valor, nota, icono: Icono, destacada = false, className = '' }) {
  return (
    <div className={`rounded-tarjeta p-4 shadow-suave sm:p-5 ${destacada ? 'bg-bosque-900 text-crema' : 'bg-white'} ${className}`}>
      <p className={`flex items-center gap-2 text-sm font-bold ${destacada ? 'text-hoja-200' : 'text-suave'}`}>
        {Icono && <Icono className="size-4 shrink-0" aria-hidden="true" />}
        {etiqueta}
      </p>
      <p className={`mt-1 font-display text-3xl font-bold leading-tight tabular-nums sm:text-4xl ${destacada ? 'text-white' : 'text-bosque-900'}`}>{valor}</p>
      {nota && <p className={`mt-1 text-xs ${destacada ? 'text-hoja-200' : 'text-suave'}`}>{nota}</p>}
    </div>
  );
}
