import { useState } from 'react';
import { TIPOS_NEGOCIO } from '../../utilidades/formato.js';
import Boton from '../ui/Boton.jsx';
import Campo from '../ui/Campo.jsx';
import Modal from '../ui/Modal.jsx';

export const ORDENES = {
  DISTANCE: 'Más cercanas',
  DEADLINE: 'Terminan primero',
  PRICE: 'Menor precio',
  NEWEST: 'Más recientes',
};

const PRECIOS_MAXIMOS = [
  { valor: '', etiqueta: 'Sin límite' },
  { valor: '5000', etiqueta: 'Hasta $5.000' },
  { valor: '10000', etiqueta: 'Hasta $10.000' },
  { valor: '15000', etiqueta: 'Hasta $15.000' },
];

const RADIOS = ['2', '5', '10', '25', '50'];

/** Filtros avanzados en una hoja inferior (móvil) o modal centrado (escritorio). */
export default function PanelFiltros({ abierto, alCerrar, valores, alAplicar }) {
  const [borrador, setBorrador] = useState(valores);

  // Cada vez que se abre, parte de los filtros vigentes.
  const [ultimoAbierto, setUltimoAbierto] = useState(abierto);
  if (abierto !== ultimoAbierto) {
    setUltimoAbierto(abierto);
    if (abierto) setBorrador(valores);
  }

  const cambiar = (campo) => (evento) => setBorrador((previo) => ({ ...previo, [campo]: evento.target.value }));

  const aplicar = (evento) => {
    evento.preventDefault();
    alAplicar(borrador);
    alCerrar();
  };

  const limpiar = () => {
    alAplicar({ ...valores, maxPrice: '', radiusKm: '10', sort: 'DISTANCE', businessType: '', free: '' });
    alCerrar();
  };

  return (
    <Modal abierto={abierto} alCerrar={alCerrar} titulo="Filtros">
      <form onSubmit={aplicar} className="space-y-5">
        <Campo componente="select" etiqueta="Ordenar por" value={borrador.sort} onChange={cambiar('sort')}>
          {Object.entries(ORDENES).map(([valor, etiqueta]) => (
            <option key={valor} value={valor}>{etiqueta}</option>
          ))}
        </Campo>

        <Campo componente="select" etiqueta="Distancia máxima" value={borrador.radiusKm} onChange={cambiar('radiusKm')}>
          {RADIOS.map((radio) => (
            <option key={radio} value={radio}>{radio} km</option>
          ))}
        </Campo>

        <Campo componente="select" etiqueta="Precio" value={borrador.maxPrice} onChange={cambiar('maxPrice')}>
          {PRECIOS_MAXIMOS.map(({ valor, etiqueta }) => (
            <option key={valor} value={valor}>{etiqueta}</option>
          ))}
        </Campo>

        <Campo componente="select" etiqueta="Tipo de negocio" value={borrador.businessType} onChange={cambiar('businessType')}>
          <option value="">Todos</option>
          {Object.entries(TIPOS_NEGOCIO).map(([valor, etiqueta]) => (
            <option key={valor} value={valor}>{etiqueta}</option>
          ))}
        </Campo>

        <label className="flex min-h-12 items-center gap-3 rounded-control bg-hoja-50 px-4 font-bold text-bosque-900">
          <input
            type="checkbox"
            className="size-5 accent-bosque-700"
            checked={borrador.free === 'true'}
            onChange={(evento) => setBorrador((previo) => ({ ...previo, free: evento.target.checked ? 'true' : '' }))}
          />
          Solo productos gratuitos
        </label>

        <div className="flex gap-3 pt-2">
          <Boton variante="borde" className="flex-1" onClick={limpiar}>
            Limpiar
          </Boton>
          <Boton type="submit" className="flex-1">
            Ver resultados
          </Boton>
        </div>
      </form>
    </Modal>
  );
}
