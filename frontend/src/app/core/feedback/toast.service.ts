import { Injectable, Signal, signal } from '@angular/core';

export type ToastKind = 'success' | 'error';

export interface Toast {
  readonly id: number;
  readonly kind: ToastKind;
  readonly text: string;
}

/** Cuánto tarda en cerrarse solo un toast de éxito. */
export const SUCCESS_TOAST_MS = 5000;
/** Cuántos toasts se muestran a la vez. */
export const MAX_VISIBLE_TOASTS = 3;

interface Countdown {
  handle: ReturnType<typeof setTimeout> | null;
  /** Milisegundos que le quedan antes de cerrarse. */
  remaining: number;
  /** Cuándo empezó a correr el último tramo, para descontarlo al pausar. */
  startedAt: number;
}

/**
 * Los avisos de resultado de una operación (`add-action-dialogs`): el éxito se cierra solo y el fallo se queda hasta
 * que la persona lo cierra. Se muestran hasta {@link MAX_VISIBLE_TOASTS}: al llegar uno más sale el éxito más antiguo
 * y, si no hay ninguno, el más antiguo de todos, de modo que un mensaje nuevo nunca se descarta. Pausar y reanudar
 * permiten que el cursor o el foco sobre un toast detengan su cierre automático.
 */
@Injectable({ providedIn: 'root' })
export class ToastService {
  private readonly toastsSignal = signal<readonly Toast[]>([]);
  private readonly countdowns = new Map<number, Countdown>();
  private nextId = 1;

  readonly toasts: Signal<readonly Toast[]> = this.toastsSignal.asReadonly();

  success(text: string): number {
    return this.add('success', text);
  }

  /** Un fallo no se cierra solo: la persona debe haberlo visto. */
  error(text: string): number {
    return this.add('error', text);
  }

  dismiss(id: number): void {
    this.stopCountdown(id);
    this.countdowns.delete(id);
    this.toastsSignal.update((items) => items.filter((toast) => toast.id !== id));
  }

  /** Detiene el cierre automático conservando el tiempo que le quedaba; no hace nada con un fallo. */
  pause(id: number): void {
    const countdown = this.countdowns.get(id);
    if (!countdown || countdown.handle === null) return;
    clearTimeout(countdown.handle);
    countdown.handle = null;
    countdown.remaining = Math.max(0, countdown.remaining - (Date.now() - countdown.startedAt));
  }

  /** Retoma el cierre automático con el tiempo que quedaba; no hace nada si no estaba pausado. */
  resume(id: number): void {
    const countdown = this.countdowns.get(id);
    if (!countdown || countdown.handle !== null) return;
    this.startCountdown(id, countdown, countdown.remaining);
  }

  private add(kind: ToastKind, text: string): number {
    const id = this.nextId++;
    this.toastsSignal.update((items) => this.withinLimit([...items, { id, kind, text }]));
    if (kind === 'success') {
      const countdown: Countdown = { handle: null, remaining: SUCCESS_TOAST_MS, startedAt: 0 };
      this.countdowns.set(id, countdown);
      this.startCountdown(id, countdown, SUCCESS_TOAST_MS);
    }
    return id;
  }

  private startCountdown(id: number, countdown: Countdown, milliseconds: number): void {
    countdown.startedAt = Date.now();
    countdown.remaining = milliseconds;
    countdown.handle = setTimeout(() => this.dismiss(id), milliseconds);
  }

  private stopCountdown(id: number): void {
    const countdown = this.countdowns.get(id);
    if (countdown?.handle != null) clearTimeout(countdown.handle);
  }

  /** Recorta la lista al máximo: sale primero el éxito más antiguo y, a falta de éxitos, el toast más antiguo. */
  private withinLimit(items: Toast[]): Toast[] {
    const kept = [...items];
    while (kept.length > MAX_VISIBLE_TOASTS) {
      const oldestSuccess = kept.findIndex((toast) => toast.kind === 'success');
      const [removed] = kept.splice(oldestSuccess >= 0 ? oldestSuccess : 0, 1);
      this.stopCountdown(removed.id);
      this.countdowns.delete(removed.id);
    }
    return kept;
  }
}
