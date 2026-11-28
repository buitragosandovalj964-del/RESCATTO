import { COLORES_GRAFICO } from './paletaGraficos.js';
import TablaAlternativa from './TablaAlternativa.jsx';

/**
 * Ranking de magnitudes con etiqueta directa. Se dibuja con HTML/CSS (no SVG): el texto se ajusta a
 * cualquier ancho de pantalla, es seleccionable y los lectores de pantalla lo leen como lista.
 * Una sola serie y orden descendente: la longitud de la barra es el único canal visual de la cifra.
 */
export default function BarrasHorizontales({ items, unidad = 'unidades', titulo }) {
  const maximo = Math.max(1, ...items.map((item) => item.valor));
  return (
    <div>
      <ol aria-label={titulo} className="space-y-3">
        {items.map((item, indice) => (
          <li key={item.nombre}>
            <div className="flex items-baseline justify-between gap-3 text-sm">
              <span className="min-w-0 truncate font-bold" title={item.nombre}>
                <span className="mr-2 text-suave tabular-nums">{indice + 1}.</span>{item.nombre}
              </span>
              <span className="shrink-0 font-extrabold tabular-nums">{item.valor} <span className="font-normal text-suave">{unidad}</span></span>
            </div>
            <div className="mt-1 h-2.5 w-full overflow-hidden rounded-full bg-arena-100" aria-hidden="true">
              <div className="h-full rounded-full" style={{ width: `${(item.valor / maximo) * 100}%`, backgroundColor: COLORES_GRAFICO.recogidas }} />
            </div>
          </li>
        ))}
      </ol>
      <TablaAlternativa titulo={titulo} columnas={['Producto', `Unidades recogidas`]} filas={items.map((item) => [item.nombre, item.valor])} />
    </div>
  );
}
