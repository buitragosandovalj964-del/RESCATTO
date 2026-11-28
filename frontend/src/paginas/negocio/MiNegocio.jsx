import { CircleCheck, Clock, TriangleAlert } from 'lucide-react';
import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { negocioApi } from '../../api/negocioApi.js';
import SelectorUbicacion from '../../componentes/negocio/SelectorUbicacion.jsx';
import Boton from '../../componentes/ui/Boton.jsx';
import Campo from '../../componentes/ui/Campo.jsx';
import { Esqueleto } from '../../componentes/ui/Esqueleto.jsx';
import { useToast } from '../../componentes/ui/Toasts.jsx';
import { mensajeDeError, useConsulta } from '../../hooks/useConsulta.js';
import { TIPOS_NEGOCIO } from '../../utilidades/formato.js';

const VACIO = { name: '', description: '', businessType: 'BAKERY', address: '', neighborhood: '', city: 'Bucaramanga', phone: '', openingHours: '', imageUrl: '' };

export const ESTADOS_NEGOCIO = {
  PENDING: { texto: 'En revisión', icono: Clock, clases: 'bg-naranja-50 text-naranja-700', detalle: 'Estamos revisando tu negocio. Cuando lo verifiquemos podrás publicar.' },
  VERIFIED: { texto: 'Verificado', icono: CircleCheck, clases: 'bg-hoja-100 text-bosque-800', detalle: 'Tu negocio está verificado y puede publicar excedentes.' },
  REJECTED: { texto: 'Requiere correcciones', icono: TriangleAlert, clases: 'bg-peligro-suave text-peligro', detalle: 'Corrige los datos indicados y guarda: volverá a revisión.' },
  SUSPENDED: { texto: 'Suspendido', icono: TriangleAlert, clases: 'bg-peligro-suave text-peligro', detalle: 'Tu negocio está suspendido y no puede editarse ni publicar.' },
};

/** Registro y edición del establecimiento. Una sola pantalla para ambos casos. */
export default function MiNegocio() {
  const navegar = useNavigate();
  const toast = useToast();
  const { datos: negocio, cargando, error, reintentar } = useConsulta((signal) => negocioApi.obtenerMiNegocio(signal), []);
  const [formulario, setFormulario] = useState(VACIO);
  const [punto, setPunto] = useState(null);
  const [errores, setErrores] = useState({});
  const [errorGeneral, setErrorGeneral] = useState('');
  const [guardando, setGuardando] = useState(false);

  useEffect(() => {
    if (negocio) {
      setFormulario({ ...VACIO, ...Object.fromEntries(Object.entries(negocio).map(([k, v]) => [k, v ?? ''])) });
      setPunto({ latitud: Number(negocio.latitude), longitud: Number(negocio.longitude) });
    }
  }, [negocio]);

  const cambiar = (campo) => (evento) => setFormulario((previo) => ({ ...previo, [campo]: evento.target.value }));
  const esNuevo = !cargando && !negocio && !error;
  const suspendido = negocio?.verificationStatus === 'SUSPENDED';

  const guardar = async (evento) => {
    evento.preventDefault();
    setErrores({});
    setErrorGeneral('');
    if (!punto || !Number.isFinite(punto.latitud) || !Number.isFinite(punto.longitud)) {
      setErrores({ ubicacion: 'Toca el mapa para fijar la ubicación de tu negocio.' });
      return;
    }
    setGuardando(true);
    const cuerpo = { ...formulario, latitude: punto.latitud, longitude: punto.longitud };
    ['description', 'neighborhood', 'phone', 'openingHours', 'imageUrl'].forEach((campo) => { if (!cuerpo[campo]) cuerpo[campo] = null; });
    try {
      if (negocio) {
        await negocioApi.actualizarNegocio(cuerpo);
        toast.exito('Cambios guardados');
        reintentar();
      } else {
        await negocioApi.registrarNegocio(cuerpo);
        toast.exito('¡Negocio registrado! Lo revisaremos pronto.');
        navegar('/negocio');
      }
    } catch (fallo) {
      const porCampo = fallo?.response?.data?.errors;
      if (porCampo) setErrores({ ...porCampo, ubicacion: porCampo.latitude ?? porCampo.longitude });
      else setErrorGeneral(mensajeDeError(fallo));
    } finally {
      setGuardando(false);
    }
  };

  if (cargando) return <div className="mx-auto max-w-2xl space-y-4" aria-busy="true"><Esqueleto className="h-10 w-1/2" /><Esqueleto className="h-96 w-full rounded-tarjeta" /></div>;
  if (error) return <p role="alert" className="text-center text-peligro">No pudimos cargar tu negocio. <button type="button" onClick={reintentar} className="font-extrabold underline">Reintentar</button></p>;

  const estado = negocio && ESTADOS_NEGOCIO[negocio.verificationStatus];
  const Icono = estado?.icono;

  return (
    <div className="mx-auto max-w-2xl">
      <h1 className="text-3xl sm:text-4xl">{esNuevo ? 'Registra tu negocio' : 'Mi negocio'}</h1>
      {esNuevo && <p className="mt-2 text-lg text-suave">Cuéntanos de tu establecimiento. Un administrador lo revisará antes de que puedas publicar.</p>}

      {estado && (
        <div role="status" className={`mt-5 flex gap-3 rounded-tarjeta p-4 ${estado.clases}`}>
          <Icono className="mt-0.5 size-5 shrink-0" aria-hidden="true" />
          <div>
            <p className="font-extrabold">{estado.texto}</p>
            <p className="text-sm">{estado.detalle}</p>
            {negocio.statusReason && <p className="mt-1 text-sm font-bold">Motivo: {negocio.statusReason}</p>}
          </div>
        </div>
      )}

      <form onSubmit={guardar} className="mt-8 space-y-5" noValidate>
        <fieldset disabled={suspendido} className="space-y-5">
          <Campo etiqueta="Nombre del negocio" value={formulario.name} onChange={cambiar('name')} error={errores.name} required />
          <Campo componente="select" etiqueta="Tipo de establecimiento" value={formulario.businessType} onChange={cambiar('businessType')} error={errores.businessType}>
            {Object.entries(TIPOS_NEGOCIO).map(([valor, etiqueta]) => <option key={valor} value={valor}>{etiqueta}</option>)}
          </Campo>
          <Campo componente="textarea" rows={3} etiqueta="Descripción (opcional)" value={formulario.description} onChange={cambiar('description')} error={errores.description} />
          <Campo etiqueta="Dirección" value={formulario.address} onChange={cambiar('address')} error={errores.address} autoComplete="street-address" required />
          <div className="grid gap-5 sm:grid-cols-2">
            <Campo etiqueta="Barrio" value={formulario.neighborhood} onChange={cambiar('neighborhood')} error={errores.neighborhood} />
            <Campo etiqueta="Ciudad" value={formulario.city} onChange={cambiar('city')} error={errores.city} required />
          </div>
          <div className="grid gap-5 sm:grid-cols-2">
            <Campo etiqueta="Teléfono" tipo="tel" inputMode="tel" value={formulario.phone} onChange={cambiar('phone')} error={errores.phone} />
            <Campo etiqueta="Horario de atención" value={formulario.openingHours} onChange={cambiar('openingHours')} error={errores.openingHours} placeholder="Lun-Sáb 6:00-19:00" />
          </div>
          <SelectorUbicacion punto={punto} alCambiar={setPunto} error={errores.ubicacion} />
          <Campo etiqueta="Imagen del negocio (URL, opcional)" value={formulario.imageUrl} onChange={cambiar('imageUrl')} error={errores.imageUrl}
            ayuda="Debe empezar por https:// o por una ruta propia, por ejemplo /demo/panaderia-vitrina.jpg" />
        </fieldset>

        {errorGeneral && <p role="alert" className="rounded-control bg-peligro-suave px-4 py-3 text-sm font-bold text-peligro">{errorGeneral}</p>}
        {!suspendido && <Boton type="submit" tamano="lg" cargando={guardando} className="w-full sm:w-auto">{esNuevo ? 'Registrar negocio' : 'Guardar cambios'}</Boton>}
      </form>
    </div>
  );
}
