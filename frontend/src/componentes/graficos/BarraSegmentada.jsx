import { RESULTADOS_UNIDADES } from './paletaGraficos.js';
import TablaAlternativa from './TablaAlternativa.jsx';

/**
 * Desglose de un total en partes (recogidas / sin vender / no recogidas) en UNA barra segmentada.
 * Reglas aplicadas: separación de 2 px de superficie entre segmentos, orden fijo, leyenda con texto y cifra
 * (la leyenda no usa el color de la serie para el texto) y tabla alternativa. Las partes en cero no se dibujan.
 */
export default function BarraSegmentada({ valores, titulo }) {
  const total = RESULTADOS_UNIDADES.reduce((suma, parte) => suma + (valores[parte.clave] ?? 0), 0);
  const partes = RESULTADOS_UNIDADES.map((parte) => ({ ...parte, valor: valores[parte.clave] ?? 0 }));
  const porcentaje = (valor) => (total === 0 ? 0 : (valor / total) * 100);
  const formatoPorcentaje = (valor) => `${porcentaje(valor).toLocaleString('es-CO', { maximumFractionDigits: 0 })} %`;

  if (total === 0) {
    return <p className="rounded-control bg-arena-50 p-4 text-sm text-suave">Cuando tus publicaciones terminen, aquí verás cuántas unidades se recogieron, cuántas no y cuántas quedaron sin vender.</p>;
  }

  const resumen = partes.map((parte) => `${parte.etiqueta}: ${parte.valor}`).join(', ');
  return (
    <div>
      <div role="img" aria-label={`${titulo}. ${resumen}. Total ${total} unidades.`} className="flex h-8 w-full gap-0.5 overflow-hidden rounded-full">
        {partes.filter((parte) => parte.valor > 0).map((parte) => (
          <div key={parte.clave} title={`${parte.etiqueta}: ${parte.valor}`} style={{ width: `${porcentaje(parte.valor)}%`, backgroundColor: parte.color }}
            className="h-full min-w-1.5 first:rounded-l-full last:rounded-r-full" />
        ))}
      </div>

      <ul className="mt-4 grid gap-2 sm:grid-cols-3">
        {partes.map((parte) => (
          <li key={parte.clave} className="flex items-center gap-3 rounded-control bg-arena-50 px-3 py-2.5">
            <span aria-hidden="true" className="size-3 shrink-0 rounded-sm" style={{ backgroundColor: parte.color }} />
            <span className="min-w-0 text-sm">
              <span className="block font-bold">{parte.etiqueta}</span>
              <span className="tabular-nums"><strong className="font-display text-xl">{parte.valor}</strong> <span className="text-suave">· {formatoPorcentaje(parte.valor)}</span></span>
            </span>
          </li>
        ))}
      </ul>
      <TablaAlternativa titulo={titulo} columnas={['Resultado', 'Unidades', 'Porcentaje']}
        filas={partes.map((parte) => [parte.etiqueta, parte.valor, formatoPorcentaje(parte.valor)])} />
    </div>
  );
}
