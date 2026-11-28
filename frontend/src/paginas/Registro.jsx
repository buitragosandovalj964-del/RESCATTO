import { Building2, Store, User } from 'lucide-react';
import { useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import { destinoPorRol } from '../auth/RutaProtegida.jsx';
import LayoutAuth from '../componentes/layout/LayoutAuth.jsx';
import Boton from '../componentes/ui/Boton.jsx';
import Campo from '../componentes/ui/Campo.jsx';
import { mensajeDeError } from '../hooks/useConsulta.js';

const TIPOS_CUENTA = [
  { valor: 'PERSON', etiqueta: 'Persona', ayuda: 'Quiero rescatar comida', icono: User },
  { valor: 'ORGANIZATION', etiqueta: 'Organización', ayuda: 'Fundación o comedor', icono: Building2 },
  { valor: 'BUSINESS', etiqueta: 'Negocio', ayuda: 'Tengo excedentes', icono: Store },
];

export default function Registro() {
  const { usuario, registrar } = useAuth();
  const navegar = useNavigate();
  const [tipo, setTipo] = useState('PERSON');
  const [datos, setDatos] = useState({ fullName: '', organizationName: '', email: '', phone: '', password: '' });
  const [acepta, setAcepta] = useState(false);
  const [errores, setErrores] = useState({});
  const [errorGeneral, setErrorGeneral] = useState('');
  const [cargando, setCargando] = useState(false);

  if (usuario) return <Navigate to={destinoPorRol(usuario)} replace />;

  const cambiar = (campo) => (evento) => setDatos((previos) => ({ ...previos, [campo]: evento.target.value }));

  const alEnviar = async (evento) => {
    evento.preventDefault();
    setErrores({});
    setErrorGeneral('');
    if (!acepta) {
      setErrores({ acceptTerms: 'Debes aceptar los términos y el tratamiento de datos para continuar.' });
      return;
    }
    setCargando(true);
    try {
      const esNegocio = tipo === 'BUSINESS';
      const registrado = await registrar({
        email: datos.email.trim(),
        password: datos.password,
        fullName: datos.fullName.trim(),
        phone: datos.phone.trim() || null,
        role: esNegocio ? 'BUSINESS' : 'CLIENT',
        clientType: esNegocio ? null : tipo,
        organizationName: tipo === 'ORGANIZATION' ? datos.organizationName.trim() : null,
        acceptTerms: true,
      });
      navegar(registrado.role === 'BUSINESS' ? '/negocio' : '/explorar', { replace: true });
    } catch (fallo) {
      // El backend devuelve un mapa campo -> mensaje; lo mostramos junto a cada campo.
      const porCampo = fallo?.response?.data?.errors;
      if (porCampo) setErrores(porCampo);
      else setErrorGeneral(mensajeDeError(fallo));
      setCargando(false);
    }
  };

  return (
    <LayoutAuth titulo="Crea tu cuenta" subtitulo="Es gratis y toma menos de un minuto.">
      <form onSubmit={alEnviar} className="space-y-5" noValidate>
        <fieldset>
          <legend className="mb-2 text-sm font-bold text-bosque-900">¿Cómo vas a usar RESCATTO?</legend>
          <div className="grid grid-cols-3 gap-2">
            {TIPOS_CUENTA.map(({ valor, etiqueta, ayuda, icono: Icono }) => (
              <label
                key={valor}
                className={`flex min-h-24 cursor-pointer flex-col items-center justify-center gap-1 rounded-control border-2 p-2 text-center transition-colors duration-200 has-[:focus-visible]:outline-3 has-[:focus-visible]:outline-naranja-500 ${
                  tipo === valor ? 'border-bosque-700 bg-hoja-100' : 'border-arena-200 bg-white hover:border-bosque-500'
                }`}
              >
                <input type="radio" name="tipo" value={valor} checked={tipo === valor} onChange={() => setTipo(valor)} className="sr-only" />
                <Icono className={`size-6 ${tipo === valor ? 'text-bosque-700' : 'text-suave'}`} aria-hidden="true" />
                <span className="text-sm font-extrabold">{etiqueta}</span>
                <span className="hidden text-xs text-suave sm:block">{ayuda}</span>
              </label>
            ))}
          </div>
        </fieldset>

        <Campo etiqueta={tipo === 'ORGANIZATION' ? 'Nombre del representante' : 'Nombre completo'}
          autoComplete="name" value={datos.fullName} onChange={cambiar('fullName')} error={errores.fullName} required />
        {tipo === 'ORGANIZATION' && (
          <Campo etiqueta="Nombre de la organización" value={datos.organizationName}
            onChange={cambiar('organizationName')} error={errores.organizationName} required
            ayuda="Las organizaciones pueden reservar productos gratuitos." />
        )}
        <Campo etiqueta="Correo electrónico" tipo="email" autoComplete="email" inputMode="email"
          value={datos.email} onChange={cambiar('email')} error={errores.email} required />
        <Campo etiqueta="Teléfono (opcional)" tipo="tel" autoComplete="tel" inputMode="tel"
          value={datos.phone} onChange={cambiar('phone')} error={errores.phone} />
        <Campo etiqueta="Contraseña" tipo="password" autoComplete="new-password"
          value={datos.password} onChange={cambiar('password')} error={errores.password} required
          ayuda="Mínimo 8 caracteres, con letras y números." />

        <div>
          <label className="flex items-start gap-3 text-sm">
            <input type="checkbox" checked={acepta} onChange={(evento) => setAcepta(evento.target.checked)}
              className="mt-0.5 size-5 shrink-0 accent-bosque-700" />
            <span>
              Acepto los{' '}
              <Link to="/terminos" target="_blank" className="font-extrabold text-bosque-700 underline underline-offset-4">términos y la responsabilidad del negocio</Link>{' '}
              y el tratamiento de mis datos según la{' '}
              <Link to="/privacidad" target="_blank" className="font-extrabold text-bosque-700 underline underline-offset-4">política de privacidad</Link>{' '}
              (Ley 1581 de 2012).
            </span>
          </label>
          {errores.acceptTerms && <p role="alert" className="mt-1.5 text-sm font-semibold text-peligro">{errores.acceptTerms}</p>}
        </div>

        {errorGeneral && <p role="alert" className="rounded-control bg-peligro-suave px-4 py-3 text-sm font-bold text-peligro">{errorGeneral}</p>}
        <Boton type="submit" tamano="lg" className="w-full" cargando={cargando}>Crear mi cuenta</Boton>
      </form>

      <p className="mt-8 text-center text-suave">
        ¿Ya tienes cuenta?{' '}
        <Link to="/ingresar" className="font-extrabold text-bosque-700 underline underline-offset-4">Ingresa</Link>
      </p>
    </LayoutAuth>
  );
}
