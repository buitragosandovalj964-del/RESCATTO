import { Building2, LogOut, Store, TriangleAlert, User } from 'lucide-react';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { perfilApi } from '../api/perfilApi.js';
import { useAuth } from '../auth/AuthContext.jsx';
import Boton from '../componentes/ui/Boton.jsx';
import Campo from '../componentes/ui/Campo.jsx';
import { useToast } from '../componentes/ui/Toasts.jsx';
import { destinoPorRol } from '../auth/RutaProtegida.jsx';

const ROLES = { CLIENT: 'Cliente', BUSINESS: 'Negocio', ADMIN: 'Administrador' };

export default function Perfil() {
  const { usuario, cerrarSesion, actualizarUsuario } = useAuth();
  const navegar = useNavigate();
  const toast = useToast();
  const [datos, setDatos] = useState({
    nombre: usuario.fullName, telefono: usuario.phone ?? '', nombreOrganizacion: usuario.organizationName ?? '',
  });
  const [errores, setErrores] = useState({});
  const [guardando, setGuardando] = useState(false);
  const esOrganizacion = usuario.clientType === 'ORGANIZATION';
  const restringido = usuario.restrictedUntil && new Date(usuario.restrictedUntil) > new Date();

  const cambiar = (campo) => (evento) => setDatos((previos) => ({ ...previos, [campo]: evento.target.value }));

  const guardar = async (evento) => {
    evento.preventDefault();
    setErrores({});
    setGuardando(true);
    try {
      actualizarUsuario(await perfilApi.actualizar(datos));
      toast.exito('Perfil actualizado');
    } catch (fallo) {
      const porCampo = fallo?.response?.data?.errors;
      if (porCampo) setErrores({ nombre: porCampo.fullName, telefono: porCampo.phone, nombreOrganizacion: porCampo.organizationName });
      else toast.error(fallo?.response?.data?.detail ?? 'No pudimos guardar los cambios.');
    } finally {
      setGuardando(false);
    }
  };

  const salir = async () => {
    await cerrarSesion();
    navegar('/');
  };

  const Icono = usuario.role === 'BUSINESS' ? Store : esOrganizacion ? Building2 : User;

  return (
    <div className="mx-auto max-w-xl px-4 py-6 sm:px-6">
      <div className="flex items-center gap-4">
        <span className="grid size-16 place-items-center rounded-full bg-bosque-700 text-white"><Icono className="size-8" aria-hidden="true" /></span>
        <div>
          <h1 className="text-3xl">{usuario.fullName}</h1>
          <p className="text-suave">{ROLES[usuario.role]}{esOrganizacion && ` · ${usuario.organizationName}`} · {usuario.email}</p>
        </div>
      </div>

      {restringido && (
        <p role="status" className="mt-6 flex gap-3 rounded-tarjeta bg-naranja-50 p-4 text-sm font-semibold text-naranja-700">
          <TriangleAlert className="size-5 shrink-0" aria-hidden="true" />
          Tus reservas están pausadas hasta el {new Date(usuario.restrictedUntil).toLocaleDateString('es-CO', { day: 'numeric', month: 'long' })} por acumular inasistencias. Puedes seguir explorando.
        </p>
      )}

      <form onSubmit={guardar} className="mt-8 space-y-5" noValidate>
        <h2 className="text-2xl">Mis datos</h2>
        <Campo etiqueta="Nombre" value={datos.nombre} onChange={cambiar('nombre')} error={errores.nombre} autoComplete="name" />
        {esOrganizacion && <Campo etiqueta="Nombre de la organización" value={datos.nombreOrganizacion} onChange={cambiar('nombreOrganizacion')} error={errores.nombreOrganizacion} />}
        <Campo etiqueta="Teléfono" tipo="tel" inputMode="tel" value={datos.telefono} onChange={cambiar('telefono')} error={errores.telefono} autoComplete="tel" />
        <Campo etiqueta="Correo electrónico" value={usuario.email} disabled ayuda="El correo no se puede cambiar." />
        <Boton type="submit" cargando={guardando} className="w-full sm:w-auto">Guardar cambios</Boton>
      </form>

      <div className="mt-10 flex flex-wrap gap-3 border-t border-arena-200 pt-6">
        {usuario.role !== 'CLIENT' && <Boton to={destinoPorRol(usuario)} variante="suave">Ir a mi panel</Boton>}
        <Boton variante="borde" icono={LogOut} onClick={salir}>Cerrar sesión</Boton>
      </div>
    </div>
  );
}
