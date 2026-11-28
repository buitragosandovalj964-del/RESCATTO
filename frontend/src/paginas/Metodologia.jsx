import { TriangleAlert } from 'lucide-react';
import { Link } from 'react-router-dom';
import { publicacionesApi } from '../api/publicacionesApi.js';
import TablaAlternativa from '../componentes/graficos/TablaAlternativa.jsx';
import Boton from '../componentes/ui/Boton.jsx';
import EstadoVacio from '../componentes/ui/EstadoVacio.jsx';
import { Esqueleto } from '../componentes/ui/Esqueleto.jsx';
import { useConsulta } from '../hooks/useConsulta.js';

/** Metodología pública del impacto: la fórmula, los factores EXACTOS que usa el sistema y sus límites. */
export default function Metodologia() {
  const { datos, cargando, error, reintentar } = useConsulta((signal) => publicacionesApi.impacto(null, signal), []);
  const metodologia = datos?.methodology;

  return (
    <article className="mx-auto max-w-3xl px-4 py-8 sm:px-6">
      <Link to="/impacto" className="inline-flex min-h-11 items-center font-extrabold text-bosque-700">← Impacto</Link>
      <h1 className="mt-2 text-4xl">Cómo calculamos el impacto</h1>

      <section className="mt-8">
        <h2 className="text-2xl">Qué contamos</h2>
        <p className="mt-2 text-lg">
          Solo cuentan las reservas que el negocio confirmó como <strong>entregadas</strong> con el código de recogida. Una reserva cancelada, vencida
          o pendiente no suma. Los totales, las zonas y las categorías se calculan directamente desde la base de datos, sin cifras escritas a mano.
        </p>
      </section>

      <section className="mt-8">
        <h2 className="text-2xl">Cómo estimamos los kilos</h2>
        {cargando ? <Esqueleto className="mt-3 h-40 w-full rounded-tarjeta" /> : error ? (
          <EstadoVacio icono={TriangleAlert} titulo="No pudimos cargar la metodología" accion={<Boton onClick={reintentar}>Reintentar</Boton>} />
        ) : (
          <>
            <p className="mt-2 rounded-control bg-hoja-50 p-4 font-mono text-sm sm:text-base">{metodologia.formula}</p>
            <p className="mt-3 text-lg">
              Una «unidad» es lo que el negocio publica: una porción, una pieza o una bolsa. Como no pesamos cada producto, usamos un
              <strong> factor de kilos por unidad según la categoría</strong>. Estos son los factores que usa el sistema ahora mismo:
            </p>
            <div className="mt-3 overflow-hidden rounded-tarjeta bg-white shadow-suave">
              <table className="w-full text-left">
                <caption className="sr-only">Kilos estimados por unidad según la categoría</caption>
                <thead className="bg-arena-100"><tr><th scope="col" className="px-4 py-3 font-extrabold">Categoría</th><th scope="col" className="px-4 py-3 text-right font-extrabold">Kg por unidad</th></tr></thead>
                <tbody>
                  {metodologia.kgFactors.map((factor) => (
                    <tr key={factor.category} className="border-t border-arena-200">
                      <th scope="row" className="px-4 py-2.5 font-bold">{factor.category}</th>
                      <td className="px-4 py-2.5 text-right tabular-nums">{Number(factor.kgPerUnit).toLocaleString('es-CO', { minimumFractionDigits: 2 })}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <p className="mt-4 rounded-tarjeta border-2 border-naranja-100 bg-naranja-50 p-4 text-naranja-700">
              <strong>Límites:</strong> {metodologia.limitations}
            </p>
          </>
        )}
      </section>

      <section className="mt-8">
        <h2 className="text-2xl">Qué no afirmamos</h2>
        <ul className="mt-2 list-disc space-y-1 pl-6 text-lg">
          <li>No convertimos kilos en CO₂, agua ni «árboles salvados»: no tenemos una metodología validada para hacerlo.</li>
          <li>No comparamos nuestras cifras con las estadísticas nacionales de pérdida de alimentos: son escalas y alcances distintos.</li>
          <li>No decimos que un alimento sea seguro: la calidad e inocuidad son responsabilidad de cada negocio.</li>
        </ul>
      </section>

      <section className="mt-8">
        <h2 className="text-2xl">Datos de contexto y su fuente</h2>
        <p className="mt-2 text-lg">
          Departamento Nacional de Planeación (DNP), <em>Pérdida y desperdicio de alimentos en Colombia</em>, marzo de 2016 (usa las hojas de balance de
          alimentos de la FAO de 2013): 9,76 millones de toneladas al año, el 34 % de la oferta nacional.{' '}
          <a href="https://colaboracion.dnp.gov.co/CDT/Prensa/Publicaciones/P%C3%A9rdida%20y%20desperdicio%20de%20alimentos%20en%20colombia.pdf"
            target="_blank" rel="noopener noreferrer" className="font-extrabold text-bosque-700 underline underline-offset-4">Estudio del DNP</a>.
          Es una cifra antigua y nacional; la mostramos solo como contexto del problema.
        </p>
      </section>
    </article>
  );
}
