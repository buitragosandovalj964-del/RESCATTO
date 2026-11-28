import { describe, expect, it } from 'vitest';
import {
  describirDia,
  esUrgente,
  formatearDistancia,
  formatearPrecio,
  tiempoRestante,
  tiempoRestanteCorto,
} from './formato.js';

const AHORA = new Date(2026, 5, 1, 12, 0, 0); // lunes 1 de junio de 2026, 12:00 (hora local)
const enMinutos = (minutos) => new Date(AHORA.getTime() + minutos * 60_000).toISOString();

describe('formatearPrecio', () => {
  it('usa pesos colombianos sin decimales', () => {
    expect(formatearPrecio(5000)).toMatch(/^\$\s?5\.000$/);
    expect(formatearPrecio('12000.00')).toMatch(/12\.000$/);
  });
});

describe('tiempoRestante y esUrgente', () => {
  it('muestra minutos por debajo de una hora', () => {
    expect(tiempoRestante(enMinutos(45), AHORA)).toBe('Quedan 45 min');
  });

  it('muestra horas y minutos', () => {
    expect(tiempoRestante(enMinutos(135), AHORA)).toBe('Quedan 2 h 15 min');
    expect(tiempoRestante(enMinutos(120), AHORA)).toBe('Quedan 2 h');
  });

  it('indica que finalizó cuando ya pasó', () => {
    expect(tiempoRestante(enMinutos(-1), AHORA)).toBe('Finalizó');
  });

  it('solo es urgente en la última hora', () => {
    expect(esUrgente(enMinutos(59), AHORA)).toBe(true);
    expect(esUrgente(enMinutos(60), AHORA)).toBe(false);
    expect(esUrgente(enMinutos(-5), AHORA)).toBe(false);
  });
});

describe('tiempoRestanteCorto', () => {
  it('abrevia sin la palabra "Quedan"', () => {
    expect(tiempoRestanteCorto(enMinutos(45), AHORA)).toBe('45 min');
    expect(tiempoRestanteCorto(enMinutos(177), AHORA)).toBe('2 h 57 min');
    expect(tiempoRestanteCorto(enMinutos(120), AHORA)).toBe('2 h');
    expect(tiempoRestanteCorto(enMinutos(3000), AHORA)).toBe('2 d');
    expect(tiempoRestanteCorto(enMinutos(-3), AHORA)).toBe('Finalizó');
  });
});

describe('describirDia', () => {
  it('distingue hoy y mañana', () => {
    expect(describirDia(enMinutos(30), AHORA)).toBe('Hoy');
    expect(describirDia(enMinutos(24 * 60), AHORA)).toBe('Mañana');
  });
});

describe('formatearDistancia', () => {
  it('usa metros bajo 1 km y kilómetros por encima', () => {
    expect(formatearDistancia(0.85)).toBe('850 m');
    expect(formatearDistancia(2.34)).toMatch(/^2,3 km$/);
  });

  it('devuelve null si no hay distancia', () => {
    expect(formatearDistancia(null)).toBeNull();
    expect(formatearDistancia(undefined)).toBeNull();
  });
});
