/**
 * Alternativa accesible de todo gráfico: los mismos datos en una tabla real. Quien usa lector de pantalla
 * (o prefiere números) la abre con un toque. Va plegada para no ocupar espacio.
 */
export default function TablaAlternativa({ titulo, columnas, filas }) {
  return (
    <details className="mt-3 text-sm">
      <summary className="inline-flex min-h-11 cursor-pointer items-center font-extrabold text-bosque-700 underline underline-offset-4">
        Ver como tabla
      </summary>
      <div className="mt-2 max-h-64 overflow-auto rounded-control border border-arena-200">
        <table className="w-full text-left">
          <caption className="sr-only">{titulo}</caption>
          <thead className="sticky top-0 bg-arena-100">
            <tr>
              {columnas.map((columna, indice) => (
                <th key={columna} scope="col" className={`px-3 py-2 font-extrabold ${indice > 0 ? 'text-right' : ''}`}>{columna}</th>
              ))}
            </tr>
          </thead>
          <tbody>
            {filas.map((fila) => (
              <tr key={fila[0]} className="border-t border-arena-200">
                {fila.map((celda, indice) => (
                  indice === 0
                    ? <th key={indice} scope="row" className="px-3 py-1.5 font-bold">{celda}</th>
                    : <td key={indice} className="px-3 py-1.5 text-right tabular-nums">{celda}</td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </details>
  );
}
