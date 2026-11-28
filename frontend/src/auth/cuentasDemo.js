/**
 * Cuentas de demostración (ficticias). Las crea el seeder de datos de ejemplo.
 * Se muestran como chips de acceso rápido en el ingreso para que cualquiera pueda explorar cada rol.
 * Se ocultan con VITE_MOSTRAR_CUENTAS_DEMO=false.
 */
export const MOSTRAR_CUENTAS_DEMO = import.meta.env.VITE_MOSTRAR_CUENTAS_DEMO !== 'false';

export const CUENTAS_DEMO = [
  { rol: 'Cliente', correo: 'cliente@demo.rescatto.app', contrasena: 'Demo1234' },
  { rol: 'Negocio', correo: 'negocio@demo.rescatto.app', contrasena: 'Demo1234' },
  { rol: 'Admin', correo: 'admin@demo.rescatto.app', contrasena: 'Demo1234' },
];
