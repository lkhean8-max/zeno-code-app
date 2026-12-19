export class GameTimer {
  constructor(onTick) { this.onTick = onTick; this.running = false; this.startTime = 0; this.elapsed = 0; this.rafId = null; }
  start() {
    if (this.running) return;
    this.running = true;
    this.startTime = performance.now() - this.elapsed;
    const step = (now) => {
      if (!this.running) return;
      this.elapsed = now - this.startTime;
      this.onTick(this.elapsed);
      this.rafId = requestAnimationFrame(step);
    };
    this.rafId = requestAnimationFrame(step);
  }
  stop() { this.running = false; if (this.rafId) cancelAnimationFrame(this.rafId); return this.elapsed; }
  reset() { this.stop(); this.elapsed = 0; this.onTick(0); }
  static format(ms) {
    const t = Math.floor(ms / 1000), m = Math.floor(t / 60), s = t % 60, c = Math.floor((ms % 1000) / 10);
    return `${String(m).padStart(2,'0')}:${String(s).padStart(2,'0')}.${String(c).padStart(2,'0')}`;
  }
}
