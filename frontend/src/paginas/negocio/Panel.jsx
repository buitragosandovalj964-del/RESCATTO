import { ArrowRight, Store } from 'lucide-react';
import { Link } from 'react-router-dom';
import { negocioApi } from '../../api/negocioApi.js';
import Boton from '../../componentes/ui/Boton.jsx';
import EstadoVacio from '../../componentes/ui/EstadoVacio.jsx';
import { Esqueleto } from '../../componentes/ui/Esqueleto.jsx';
import { useConsulta } from '../../hooks/useConsulta.js';
import { ESTADOS_NEGOCIO } from './MiNegocio.jsx';

/** Pantalla de inicio del negocio: estado de verificación y accesos. (Las métricas llegan en el paso 7.) */
export default function Panel() {
  const { datos: negocio, cargando } = useConsulta((signal) => negocioApi.obtenerMiNegocio(signal), []);

  if (cargando) return <div className="mx-auto max-w-4xl space-y-4" aria-busy="true"><Esqueleto className="h-10 w-1/2" /><Esqueleto className="h-40 w-full rounded-tarjeta" /></div>;

  if (!negocio) {
    return (
      <EstadoVacio icono={Store} titulo="Registra tu negocio para empezar"
        texto="Cuéntanos dónde estás y qué tipo de establecimiento eres. Lo revisamos y podrás publicar tus excedentes."
        accion={<Boton to="/negocio/perfil" tamano="lg">Registrar mi negocio</Boton>} />
    );
  }

  const estado = ESTADOS_NEGOCIO[negocio.verificationStatus];
  const Icono = estado.icono;
  const verificado = negocio.verificationStatus === 'VERIFIED';

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <h1 className="text-3xl sm:text-4xl">{negocio.name}</h1>
      <div role="status" className={`flex gap-3 rounded-tarjeta p-5 ${estado.clases}`}>
        <Icono className="mt-0.5 size-6 shrink-0" aria-hidden="true" />
        <div>
          <p className="font-display text-xl font-bold">{estado.texto}</p>
          <p>{estado.detalle}</p>
          {negocio.statusReason && <p className="mt-1 font-bold">Motivo: {negocio.statusReason}</p>}
        </div>
      </div>
      <div className="grid gap-4 sm:grid-cols-2">
        {[
          verificado && { a: '/negocio/publicaciones/nueva', t: 'Publicar un excedente', d: 'Crea una publicación en menos de un minuto.' },
          { a: '/negocio/publicaciones', t: 'Mis publicaciones', d: 'Gestiona lo que tienes activo, agotado o finalizado.' },
          { a: '/negocio/reservas', t: 'Reservas', d: 'Valida los códigos y confirma las entregas.' },
          { a: '/negocio/perfil', t: 'Datos del negocio', d: 'Dirección, horario y ubicación en el mapa.' },
        ].filter(Boolean).map(({ a, t, d }) => (
          <Link key={a} to={a} className="group flex items-center justify-between gap-3 rounded-tarjeta bg-white p-5 shadow-suave transition-all duration-200 hover:-translate-y-0.5 hover:shadow-elevada">
            <span><span className="block font-display text-xl">{t}</span><span className="text-sm text-suave">{d}</span></span>
            <ArrowRight className="size-5 shrink-0 text-bosque-600 transition-transform group-hover:translate-x-1" aria-hidden="true" />
          </Link>
        ))}
      </div>
    </div>
  );
}
