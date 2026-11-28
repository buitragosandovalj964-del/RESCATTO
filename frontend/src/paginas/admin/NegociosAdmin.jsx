import { BadgeCheck, LogOut, ShieldCheck, Store, TriangleAlert } from 'lucide-react';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { adminApi } from '../../api/adminApi.js';
import { useAuth } from '../../auth/AuthContext.jsx';
import Logo from '../../componentes/layout/Logo.jsx';
import Boton from '../../componentes/ui/Boton.jsx';
import Campo from '../../componentes/ui/Campo.jsx';
import EstadoVacio from '../../componentes/ui/EstadoVacio.jsx';
import { Esqueleto } from '../../componentes/ui/Esqueleto.jsx';
import Insignia from '../../componentes/ui/Insignia.jsx';
import Modal from '../../componentes/ui/Modal.jsx';
import { useToast } from '../../componentes/ui/Toasts.jsx';
import { mensajeDeError, useConsulta } from '../../hooks/useConsulta.js';
import { TIPOS_NEGOCIO } from '../../utilidades/formato.js';

const ESTADOS = {
  PENDING: ['Pendiente', 'naranja'],
  VERIFIED: ['Verificado', 'verde'],
  REJECTED: ['Rechazado', 'roja'],
  SUSPENDED: ['Suspendido', 'roja'],
};
const FILTROS = [['PENDING', 'Pendientes'], ['VERIFIED', 'Verificados'], ['REJECTED', 'Rechazados'], ['SUSPENDED', 'Suspendidos'], ['', 'Todos']];

/** Cola de verificación y moderación de negocios (solo ADMIN; la autorización real vive en el backend). */
export default function NegociosAdmin() {
  const { usuario, cerrarSesion } = useAuth();
  const navegar = useNavigate();
  const toast = useToast();
  const [estado, setEstado] = useState('PENDING');
  const [accion, setAccion] = useState(null); // { tipo: 'rechazar' | 'suspender', negocio }
  const [motivo, setMotivo] = useState('');
  const [trabajando, setTrabajando] = useState(false);
  const { datos, cargando, error, reintentar } = useConsulta((signal) => adminApi.listarNegocios({ estado }, signal), [estado]);
  const negocios = datos?.content ?? [];

  const ejecutar = async (funcion, mensaje) => {
    setTrabajando(true);
    try {
      await funcion();
      toast.exito(mensaje);
      setAccion(null);
      setMotivo('');
    } catch (fallo) {
      toast.error(mensajeDeError(fallo));
    } finally {
      setTrabajando(false);
      reintentar();
    }
  };

  const confirmarMotivo = (evento) => {
    evento.preventDefault();
    const rechazar = accion.tipo === 'rechazar';
    ejecutar(
      () => (rechazar ? adminApi.rechazar : adminApi.suspender)(accion.negocio.id, motivo),
      rechazar ? 'Negocio rechazado' : 'Negocio suspendido',
    );
  };

  const salir = async () => {
    await cerrarSesion();
    navegar('/');
  };

  return (
    <div className="min-h-dvh bg-crema">
      <header className="flex h-16 items-center justify-between border-b border-arena-200 px-4 sm:px-8">
        <Logo to="/admin" />
        <div className="flex items-center gap-3">
          <span className="hidden items-center gap-2 text-sm font-bold text-suave sm:flex">
            <ShieldCheck className="size-4" aria-hidden="true" />
            {usuario.fullName}
          </span>
          <button type="button" onClick={salir} aria-label="Cerrar sesión" className="grid size-11 place-items-center rounded-full text-suave hover:bg-arena-100">
            <LogOut className="size-5" aria-hidden="true" />
          </button>
        </div>
      </header>

      <main className="mx-auto max-w-4xl px-4 py-8 sm:px-6">
        <h1 className="text-3xl sm:text-4xl">Verificación de negocios</h1>
        <p className="mt-1 text-suave">Revisa cada negocio antes de que pueda publicar. Los más antiguos aparecen primero.</p>

        <div role="group" aria-label="Filtrar por estado" className="mt-5 flex flex-wrap gap-2">
          {FILTROS.map(([valor, etiqueta]) => (
            <button key={valor} type="button" aria-pressed={estado === valor} onClick={() => setEstado(valor)}
              className={`min-h-10 rounded-full border-2 px-4 text-sm font-extrabold transition-colors ${estado === valor ? 'border-bosque-700 bg-bosque-700 text-white' : 'border-arena-200 bg-white hover:border-bosque-500'}`}>
              {etiqueta}
            </button>
          ))}
        </div>

        <div className="mt-6" aria-live="polite">
          {cargando && negocios.length === 0 ? (
            <div className="space-y-3" aria-busy="true">{[1, 2].map((n) => <Esqueleto key={n} className="h-36 rounded-tarjeta" />)}</div>
          ) : error ? (
            <EstadoVacio icono={TriangleAlert} titulo="No pudimos cargar los negocios" accion={<Boton onClick={reintentar}>Reintentar</Boton>} />
          ) : negocios.length === 0 ? (
            <EstadoVacio icono={BadgeCheck} titulo="Nada por revisar aquí" texto="No hay negocios en este estado." />
          ) : (
            <ul className="space-y-4">
              {negocios.map(({ business: negocio, ownerEmail, ownerName }) => {
                const [texto, variante] = ESTADOS[negocio.verificationStatus];
                return (
                  <li key={negocio.id} className="animar-aparecer rounded-tarjeta bg-white p-5 shadow-suave">
                    <Insignia variante={variante}>{texto}</Insignia>
                    <h2 className="mt-1 flex items-center gap-2 font-display text-xl">
                      <Store className="size-5 shrink-0 text-bosque-600" aria-hidden="true" />
                      {negocio.name}
                    </h2>
                    <p className="text-sm text-suave">{TIPOS_NEGOCIO[negocio.businessType]} · {negocio.address}, {negocio.neighborhood && `${negocio.neighborhood}, `}{negocio.city}</p>
                    <p className="text-sm text-suave">Dueño: {ownerName} · {ownerEmail}</p>
                    {negocio.statusReason && <p className="mt-1 text-sm font-bold">Motivo: {negocio.statusReason}</p>}
                    <div className="mt-4 flex flex-wrap gap-2">
                      {negocio.verificationStatus === 'PENDING' && (
                        <>
                          <Boton tamano="sm" cargando={trabajando} onClick={() => ejecutar(() => adminApi.verificar(negocio.id), 'Negocio verificado')}>Verificar</Boton>
                          <Boton tamano="sm" variante="peligro" onClick={() => setAccion({ tipo: 'rechazar', negocio })}>Rechazar</Boton>
                        </>
                      )}
                      {negocio.verificationStatus === 'VERIFIED' && (
                        <Boton tamano="sm" variante="borde" onClick={() => setAccion({ tipo: 'suspender', negocio })}>Suspender</Boton>
                      )}
                      {negocio.verificationStatus === 'SUSPENDED' && (
                        <Boton tamano="sm" cargando={trabajando} onClick={() => ejecutar(() => adminApi.reactivar(negocio.id), 'Negocio reactivado')}>Reactivar</Boton>
                      )}
                    </div>
                  </li>
                );
              })}
            </ul>
          )}
        </div>
      </main>

      <Modal abierto={Boolean(accion)} alCerrar={() => !trabajando && setAccion(null)} titulo={accion?.tipo === 'rechazar' ? 'Rechazar negocio' : 'Suspender negocio'}>
        {accion && (
          <form className="space-y-4" onSubmit={confirmarMotivo}>
            <p>«{accion.negocio.name}». El motivo es obligatorio y lo verá el dueño.</p>
            <Campo etiqueta="Motivo" value={motivo} onChange={(evento) => setMotivo(evento.target.value)} maxLength={300} required />
            <div className="flex gap-3">
              <Boton variante="borde" className="flex-1" onClick={() => setAccion(null)} disabled={trabajando}>Volver</Boton>
              <Boton type="submit" variante="peligro" className="flex-1" cargando={trabajando} disabled={!motivo.trim()}>Confirmar</Boton>
            </div>
          </form>
        )}
      </Modal>
    </div>
  );
}
