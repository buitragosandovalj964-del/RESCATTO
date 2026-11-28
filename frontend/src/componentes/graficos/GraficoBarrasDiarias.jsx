import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { useMediaQuery } from '../../hooks/useMediaQuery.js';
import { formatearPrecio } from '../../utilidades/formato.js';
import { COLORES_GRAFICO } from './paletaGraficos.js';
import TablaAlternativa from './TablaAlternativa.jsx';

const formatoDiaLargo = new Intl.DateTimeFormat('es-CO', { weekday: 'long', day: 'numeric', month: 'long' });
const formatoDiaCorto = new Intl.DateTimeFormat('es-CO', { day: 'numeric', month: 'short' });
// Las fechas llegan como "AAAA-MM-DD" (día calendario): se interpretan al mediodía local para no cruzar de día por la zona horaria.
const aFecha = (texto) => new Date(`${texto}T12:00:00`);

function EtiquetaFlotante({ active, payload }) {
  if (!active || !payload?.length) return null;
  const punto = payload[0].payload;
  return (
    <div className="rounded-control border border-arena-200 bg-white px-3 py-2 text-sm shadow-elevada">
      <p className="font-extrabold capitalize">{formatoDiaLargo.format(aFecha(punto.fecha))}</p>
      <p><span className="font-extrabold tabular-nums">{punto.unidades}</span> unidades recogidas</p>
      <p className="text-suave">{formatearPrecio(punto.ingresos)} cobrados</p>
    </div>
  );
}

/**
 * Unidades recogidas por día: UNA serie, así que no lleva leyenda (el título la nombra).
 * Marcas finas con extremo redondeado de 4 px, cuadrícula y ejes recesivos, y alternativa en tabla.
 */
export default function GraficoBarrasDiarias({ dias }) {
  const reducirMovimiento = useMediaQuery('(prefers-reduced-motion: reduce)');
  const datos = dias.map((dia) => ({ fecha: dia.date, unidades: dia.unitsPickedUp, ingresos: Number(dia.revenue) }));
  const total = datos.reduce((suma, dia) => suma + dia.unidades, 0);
  const maximo = datos.reduce((mejor, dia) => (dia.unidades > mejor.unidades ? dia : mejor), datos[0] ?? { unidades: 0 });
  const resumen = total === 0
    ? 'Todavía no hay unidades recogidas en este período.'
    : `${total} unidades recogidas en ${datos.length} días. El mejor día fue el ${formatoDiaLargo.format(aFecha(maximo.fecha))}, con ${maximo.unidades}.`;

  return (
    <div>
      <div role="img" aria-label={`Gráfico de barras de unidades recogidas por día. ${resumen}`} className="h-56 w-full sm:h-64">
        <ResponsiveContainer width="100%" height="100%">
          <BarChart data={datos} margin={{ top: 8, right: 4, bottom: 0, left: -18 }}>
            <CartesianGrid vertical={false} stroke={COLORES_GRAFICO.cuadricula} />
            <XAxis dataKey="fecha" tickFormatter={(fecha) => formatoDiaCorto.format(aFecha(fecha))} interval="preserveStartEnd"
              minTickGap={28} tickLine={false} axisLine={false} tick={{ fill: COLORES_GRAFICO.ejes, fontSize: 12 }} />
            <YAxis allowDecimals={false} tickCount={4} tickLine={false} axisLine={false} tick={{ fill: COLORES_GRAFICO.ejes, fontSize: 12 }} />
            <Tooltip content={<EtiquetaFlotante />} cursor={{ fill: '#f6efe2' }} />
            <Bar dataKey="unidades" fill={COLORES_GRAFICO.recogidas} radius={[4, 4, 0, 0]} maxBarSize={18}
              isAnimationActive={!reducirMovimiento} />
          </BarChart>
        </ResponsiveContainer>
      </div>
      <p className="mt-1 text-sm text-suave" aria-live="polite">{resumen}</p>
      <TablaAlternativa titulo="Unidades recogidas por día" columnas={['Día', 'Unidades recogidas', 'Cobrado']}
        filas={datos.filter((dia) => dia.unidades > 0 || datos.length <= 14)
          .map((dia) => [formatoDiaCorto.format(aFecha(dia.fecha)), dia.unidades, formatearPrecio(dia.ingresos)])} />
    </div>
  );
}
