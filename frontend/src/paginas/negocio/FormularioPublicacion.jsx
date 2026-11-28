import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { negocioApi } from '../../api/negocioApi.js';
import { publicacionesApi } from '../../api/publicacionesApi.js';
import Boton from '../../componentes/ui/Boton.jsx';
import Campo from '../../componentes/ui/Campo.jsx';
import { Esqueleto } from '../../componentes/ui/Esqueleto.jsx';
import { useToast } from '../../componentes/ui/Toasts.jsx';
import { mensajeDeError, useConsulta } from '../../hooks/useConsulta.js';

const FOTOS_EJEMPLO = [
  ['/demo/pan-artesanal.jpg', 'Pan artesanal'],
  ['/demo/croissants.jpg', 'Croissants'],
  ['/demo/pizza.jpg', 'Pizza'],
  ['/demo/ensalada.jpg', 'Ensalada'],
  ['/demo/hamburguesa.jpg', 'Hamburguesa'],
];

/** ISO (UTC) → valor de <input type="datetime-local"> en la hora local de quien edita. */
function aValorLocal(iso) {
  const fecha = new Date(iso);
  fecha.setMinutes(fecha.getMinutes() - fecha.getTimezoneOffset());
  return fecha.toISOString().slice(0, 16);
}

/** Valor de datetime-local (hora local) → ISO UTC para la API. */
const aIso = (valorLocal) => new Date(valorLocal).toISOString();

function horarioPorDefecto() {
  const inicio = new Date(Date.now() + 30 * 60_000);
  inicio.setMinutes(Math.ceil(inicio.getMinutes() / 15) * 15, 0, 0);
  const fin = new Date(inicio.getTime() + 3 * 3_600_000);
  return { inicio: aValorLocal(inicio.toISOString()), fin: aValorLocal(fin.toISOString()) };
}

const INICIAL = { name: '', description: '', categoryId: '1', originalPrice: '', rescuePrice: '', free: false, quantity: '5',
  pickupConditions: '', allergens: '', imageUrl: '', ...(() => { const h = horarioPorDefecto(); return { pickupStart: h.inicio, pickupDeadline: h.fin }; })() };

export default function FormularioPublicacion() {
  const { id } = useParams();
  const editando = Boolean(id);
  const navegar = useNavigate();
  const toast = useToast();
  const [formulario, setFormulario] = useState(INICIAL);
  const [errores, setErrores] = useState({});
  const [errorGeneral, setErrorGeneral] = useState('');
  const [guardando, setGuardando] = useState(false);

  const categorias = useConsulta((signal) => publicacionesApi.categorias(signal), []);
  const existente = useConsulta((signal) => (editando ? negocioApi.obtenerPublicacion(id, signal) : Promise.resolve(null)), [id]);

  useEffect(() => {
    const p = existente.datos;
    if (!p) return;
    setFormulario({
      name: p.name, description: p.description ?? '', categoryId: String(p.categoryId), originalPrice: p.originalPrice ?? '',
      rescuePrice: p.free ? '' : p.rescuePrice, free: p.free, quantity: String(p.totalQuantity),
      pickupStart: aValorLocal(p.pickupStart), pickupDeadline: aValorLocal(p.pickupDeadline),
      pickupConditions: p.pickupConditions ?? '', allergens: p.allergens ?? '', imageUrl: p.imageUrl ?? '',
    });
  }, [existente.datos]);

  const cambiar = (campo) => (evento) => setFormulario((previo) => ({ ...previo, [campo]: evento.target.value }));

  const enviar = async (evento, publicarYa) => {
    evento.preventDefault();
    setErrores({});
    setErrorGeneral('');
    setGuardando(true);
    const cuerpo = {
      name: formulario.name, description: formulario.description || null, categoryId: Number(formulario.categoryId),
      imageUrl: formulario.imageUrl || null,
      originalPrice: formulario.originalPrice === '' ? null : Number(formulario.originalPrice),
      rescuePrice: formulario.free || formulario.rescuePrice === '' ? null : Number(formulario.rescuePrice),
      free: formulario.free, quantity: Number(formulario.quantity),
      pickupStart: aIso(formulario.pickupStart), pickupDeadline: aIso(formulario.pickupDeadline),
      pickupConditions: formulario.pickupConditions || null, allergens: formulario.allergens || null,
      publishNow: publicarYa,
    };
    try {
      if (editando) {
        await negocioApi.actualizarPublicacion(id, cuerpo);
        toast.exito('Cambios guardados');
      } else {
        await negocioApi.crearPublicacion(cuerpo);
        toast.exito(publicarYa ? '¡Publicación activa! Ya la pueden reservar.' : 'Guardada como borrador.');
      }
      navegar('/negocio/publicaciones');
    } catch (fallo) {
      const porCampo = fallo?.response?.data?.errors;
      if (porCampo) setErrores(porCampo);
      else setErrorGeneral(mensajeDeError(fallo));
      setGuardando(false);
    }
  };

  if (editando && existente.cargando && !existente.datos) {
    return <div className="mx-auto max-w-2xl space-y-4" aria-busy="true"><Esqueleto className="h-10 w-1/2" /><Esqueleto className="h-96 w-full rounded-tarjeta" /></div>;
  }

  return (
    <div className="mx-auto max-w-2xl">
      <Link to="/negocio/publicaciones" className="inline-flex min-h-11 items-center font-extrabold text-bosque-700">← Publicaciones</Link>
      <h1 className="mt-2 text-3xl sm:text-4xl">{editando ? 'Editar publicación' : 'Nueva publicación'}</h1>

      <form onSubmit={(e) => enviar(e, !editando)} className="mt-8 space-y-5" noValidate>
        <Campo etiqueta="Nombre del producto" value={formulario.name} onChange={cambiar('name')} error={errores.name} placeholder="Bolsa sorpresa de panes del día" required />
        <Campo componente="textarea" rows={3} etiqueta="Descripción (opcional)" value={formulario.description} onChange={cambiar('description')} error={errores.description} />
        <Campo componente="select" etiqueta="Categoría" value={formulario.categoryId} onChange={cambiar('categoryId')} error={errores.categoryId}>
          {(categorias.datos ?? [{ id: 1, name: 'Panadería' }]).map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
        </Campo>

        <fieldset className="space-y-4 rounded-tarjeta bg-hoja-50 p-4">
          <legend className="px-1 text-sm font-bold text-bosque-900">Precio</legend>
          <label className="flex min-h-11 items-center gap-3 font-bold">
            <input type="checkbox" className="size-5 accent-bosque-700" checked={formulario.free}
              onChange={(e) => setFormulario((previo) => ({ ...previo, free: e.target.checked }))} />
            Es gratuito (donación)
          </label>
          <div className="grid gap-4 sm:grid-cols-2">
            <Campo etiqueta="Precio RESCATTO (COP)" tipo="number" inputMode="numeric" min="0" step="100" value={formulario.free ? '' : formulario.rescuePrice}
              onChange={cambiar('rescuePrice')} disabled={formulario.free} error={errores.rescuePrice} />
            <Campo etiqueta="Precio original (opcional)" tipo="number" inputMode="numeric" min="0" step="100" value={formulario.originalPrice}
              onChange={cambiar('originalPrice')} error={errores.originalPrice} ayuda="Muestra el descuento a quien compra." />
          </div>
        </fieldset>

        <Campo etiqueta="Unidades disponibles" tipo="number" inputMode="numeric" min="1" max="500" value={formulario.quantity} onChange={cambiar('quantity')} error={errores.quantity} className="sm:w-48" />

        <fieldset className="space-y-4 rounded-tarjeta bg-hoja-50 p-4">
          <legend className="px-1 text-sm font-bold text-bosque-900">Horario de recogida</legend>
          <div className="grid gap-4 sm:grid-cols-2">
            <Campo etiqueta="Desde" tipo="datetime-local" value={formulario.pickupStart} onChange={cambiar('pickupStart')} error={errores.pickupStart} />
            <Campo etiqueta="Hasta (fecha límite)" tipo="datetime-local" value={formulario.pickupDeadline} onChange={cambiar('pickupDeadline')} error={errores.pickupDeadline} />
          </div>
          <p className="text-xs text-suave">La ventana dura máximo 24 horas y la fecha límite no puede estar a más de 7 días.</p>
        </fieldset>

        <Campo etiqueta="Condiciones de recogida (opcional)" value={formulario.pickupConditions} onChange={cambiar('pickupConditions')} error={errores.pickupConditions} placeholder="Presenta tu código en caja" />
        <Campo etiqueta="Alérgenos (opcional)" value={formulario.allergens} onChange={cambiar('allergens')} error={errores.allergens}
          ayuda="Tú eres responsable de esta información. RESCATTO no la verifica." placeholder="Contiene gluten, lácteos y huevo" />

        <fieldset>
          <legend className="mb-1.5 text-sm font-bold text-bosque-900">Foto</legend>
          <div className="flex flex-wrap gap-2">
            {FOTOS_EJEMPLO.map(([url, nombre]) => (
              <button key={url} type="button" onClick={() => setFormulario((previo) => ({ ...previo, imageUrl: url }))} aria-pressed={formulario.imageUrl === url}
                className={`overflow-hidden rounded-xl border-2 transition-colors ${formulario.imageUrl === url ? 'border-bosque-700' : 'border-transparent hover:border-hoja-300'}`}>
                <img src={url} alt={nombre} className="size-16 object-cover" />
              </button>
            ))}
          </div>
          <Campo className="mt-3" etiqueta="O pega la URL de una imagen" value={formulario.imageUrl} onChange={cambiar('imageUrl')} error={errores.imageUrl}
            ayuda="https://… o una ruta propia. La subida de archivos queda para una versión futura." />
        </fieldset>

        {errorGeneral && <p role="alert" className="rounded-control bg-peligro-suave px-4 py-3 text-sm font-bold text-peligro">{errorGeneral}</p>}
        <div className="flex flex-wrap gap-3">
          {editando ? (
            <Boton type="submit" tamano="lg" cargando={guardando}>Guardar cambios</Boton>
          ) : (
            <>
              <Boton type="submit" tamano="lg" cargando={guardando}>Publicar ahora</Boton>
              <Boton variante="borde" tamano="lg" disabled={guardando} onClick={(e) => enviar(e, false)}>Guardar borrador</Boton>
            </>
          )}
        </div>
      </form>
    </div>
  );
}
