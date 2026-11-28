// Formato de datos para mostrar. Funciones puras: se prueban sin navegador.

const formateadorPrecio = new Intl.NumberFormat('es-CO', {
  style: 'currency',
  currency: 'COP',
  maximumFractionDigits: 0,
});

const formateadorHora = new Intl.DateTimeFormat('es-CO', { hour: 'numeric', minute: '2-digit', hour12: true });
const formateadorDia = new Intl.DateTimeFormat('es-CO', { weekday: 'short', day: 'numeric', month: 'short' });

export const TIPOS_NEGOCIO = {
  BAKERY: 'Panadería',
  CAFE: 'Cafetería',
  RESTAURANT: 'Restaurante',
  FRUIT_SHOP: 'Frutería',
  STORE: 'Tienda',
  SUPERMARKET: 'Supermercado',
  OTHER: 'Otro',
};

export function formatearPrecio(valor) {
  return formateadorPrecio.format(Number(valor));
}

export function formatearHora(iso) {
  return formateadorHora.format(new Date(iso)).replace(/\s/g, ' ');
}

function inicioDelDia(fecha) {
  return new Date(fecha.getFullYear(), fecha.getMonth(), fecha.getDate());
}

/** "Hoy", "Mañana" o "sáb, 6 jun" según la distancia en días a `ahora`. */
export function describirDia(iso, ahora = new Date()) {
  const dia = new Date(iso);
  const diferenciaDias = Math.round((inicioDelDia(dia) - inicioDelDia(ahora)) / 86_400_000);
  if (diferenciaDias === 0) return 'Hoy';
  if (diferenciaDias === 1) return 'Mañana';
  return formateadorDia.format(dia);
}

/** "Hoy · 5:00 p. m. – 7:30 p. m." */
export function describirVentana(inicioIso, finIso, ahora = new Date()) {
  return `${describirDia(inicioIso, ahora)} · ${formatearHora(inicioIso)} – ${formatearHora(finIso)}`;
}

/** Texto de urgencia a partir del tiempo que falta para la fecha límite. */
export function tiempoRestante(finIso, ahora = new Date()) {
  const minutos = Math.floor((new Date(finIso) - ahora) / 60_000);
  if (minutos <= 0) return 'Finalizó';
  if (minutos < 60) return `Quedan ${minutos} min`;
  const horas = Math.floor(minutos / 60);
  const resto = minutos % 60;
  if (horas < 24) return resto === 0 ? `Quedan ${horas} h` : `Quedan ${horas} h ${resto} min`;
  return `Quedan ${Math.floor(horas / 24)} d`;
}

/** Versión corta para espacios reducidos (tarjetas): "2 h 57 min", "47 min", "1 d". */
export function tiempoRestanteCorto(finIso, ahora = new Date()) {
  const minutos = Math.floor((new Date(finIso) - ahora) / 60_000);
  if (minutos <= 0) return 'Finalizó';
  if (minutos < 60) return `${minutos} min`;
  const horas = Math.floor(minutos / 60);
  if (horas >= 24) return `${Math.floor(horas / 24)} d`;
  return minutos % 60 === 0 ? `${horas} h` : `${horas} h ${minutos % 60} min`;
}

/** True cuando falta menos de una hora: la interfaz lo resalta como urgente. */
export function esUrgente(finIso, ahora = new Date()) {
  const minutos = (new Date(finIso) - ahora) / 60_000;
  return minutos > 0 && minutos < 60;
}

/** "850 m" por debajo de 1 km; "2,3 km" por encima. */
export function formatearDistancia(km) {
  if (km == null) return null;
  if (km < 1) return `${Math.max(10, Math.round((km * 1000) / 10) * 10)} m`;
  return `${km.toLocaleString('es-CO', { maximumFractionDigits: 1, minimumFractionDigits: 1 })} km`;
}
