import * as THREE from 'three';

const COLORS = { U:0xffffff, D:0xffd500, R:0xb71234, L:0xff5800, F:0x009b48, B:0x0046ad, INNER:0x111827 };
const MOVES = {
  U:{axis:'y',layer:1,angle:-Math.PI/2}, "U'":{axis:'y',layer:1,angle:Math.PI/2},
  D:{axis:'y',layer:-1,angle:Math.PI/2}, "D'":{axis:'y',layer:-1,angle:-Math.PI/2},
  R:{axis:'x',layer:1,angle:-Math.PI/2}, "R'":{axis:'x',layer:1,angle:Math.PI/2},
  L:{axis:'x',layer:-1,angle:Math.PI/2}, "L'":{axis:'x',layer:-1,angle:-Math.PI/2},
  F:{axis:'z',layer:1,angle:-Math.PI/2}, "F'":{axis:'z',layer:1,angle:Math.PI/2},
  B:{axis:'z',layer:-1,angle:Math.PI/2}, "B'":{axis:'z',layer:-1,angle:-Math.PI/2}
};
const inv = m => m.endsWith("'") ? m[0] : m + "'";

export class RubiksCube3D {
  constructor(container, opts = {}) {
    this.container = container;
    this.interactive = opts.interactive ?? true;
    this.autoSpin = opts.autoSpin ?? false;
    this.onMove = opts.onMove || (() => {});
    this.onSolveChange = opts.onSolveChange || (() => {});

    this.scene = new THREE.Scene();
    this.camera = new THREE.PerspectiveCamera(40, container.clientWidth / Math.max(container.clientHeight, 1), 0.1, 100);
    this.camera.position.set(5.2, 4.4, 5.8);
    this.camera.lookAt(0, 0, 0);

    this.renderer = new THREE.WebGLRenderer({ antialias: true, alpha: true, powerPreference: 'high-performance' });
    this.renderer.setPixelRatio(Math.min(window.devicePixelRatio, 2));
    this.renderer.setSize(container.clientWidth, Math.max(container.clientHeight, 1));
    container.appendChild(this.renderer.domElement);

    this.scene.add(new THREE.AmbientLight(0xffffff, 0.95));
    const dir = new THREE.DirectionalLight(0xffffff, 0.75);
    dir.position.set(6, 10, 8);
    this.scene.add(dir);

    this.root = new THREE.Group();
    this.scene.add(this.root);
    this.cubies = [];
    this.queue = [];
    this.animating = false;
    this.history = [];
    this.redoStack = [];
    this.pivot = new THREE.Group();

    this.build();
    this.bindDrag();
    this.resizeHandler = () => {
      const w = this.container.clientWidth, h = Math.max(this.container.clientHeight, 1);
      if (!w || !h) return;
      this.camera.aspect = w / h;
      this.camera.updateProjectionMatrix();
      this.renderer.setSize(w, h);
    };
    window.addEventListener('resize', this.resizeHandler);
    this.loop();
  }

  build() {
    this.root.clear();
    this.cubies = [];
    const geo = new THREE.BoxGeometry(0.94, 0.94, 0.94);
    for (let x = -1; x <= 1; x++) for (let y = -1; y <= 1; y++) for (let z = -1; z <= 1; z++) {
      const mats = [
        new THREE.MeshLambertMaterial({ color: x === 1 ? COLORS.R : COLORS.INNER }),
        new THREE.MeshLambertMaterial({ color: x === -1 ? COLORS.L : COLORS.INNER }),
        new THREE.MeshLambertMaterial({ color: y === 1 ? COLORS.U : COLORS.INNER }),
        new THREE.MeshLambertMaterial({ color: y === -1 ? COLORS.D : COLORS.INNER }),
        new THREE.MeshLambertMaterial({ color: z === 1 ? COLORS.F : COLORS.INNER }),
        new THREE.MeshLambertMaterial({ color: z === -1 ? COLORS.B : COLORS.INNER })
      ];
      const m = new THREE.Mesh(geo, mats);
      m.position.set(x, y, z);
      m.userData.home = new THREE.Vector3(x, y, z);
      this.root.add(m);
      this.cubies.push(m);
    }
    this.history = []; this.redoStack = []; this.queue = [];
  }

  queueMove(notation, opts = {}) {
    if (!MOVES[notation]) return;
    this.queue.push({ notation, ...opts });
    if (!this.animating) this.next();
  }

  next() {
    if (!this.queue.length) { this.animating = false; return; }
    this.animating = true;
    const item = this.queue.shift();
    const def = MOVES[item.notation];
    const active = this.cubies.filter(c => Math.round(c.position[def.axis]) === def.layer);

    this.pivot.rotation.set(0, 0, 0);
    this.root.add(this.pivot);
    active.forEach(c => this.pivot.attach(c));

    const finish = () => {
      this.pivot.rotation[def.axis] = def.angle;
      this.pivot.updateMatrixWorld();
      active.forEach(c => {
        this.root.attach(c);
        c.position.set(Math.round(c.position.x), Math.round(c.position.y), Math.round(c.position.z));
        c.rotation.set(
          Math.round(c.rotation.x / (Math.PI / 2)) * (Math.PI / 2),
          Math.round(c.rotation.y / (Math.PI / 2)) * (Math.PI / 2),
          Math.round(c.rotation.z / (Math.PI / 2)) * (Math.PI / 2)
        );
      });
      this.root.remove(this.pivot);
      if (item.record !== false) { this.history.push(item.notation); this.redoStack = []; }
      if (item.record !== false || item.isUndo || item.isRedo) this.onMove(item.notation, this.history);
      if (!item.silent) this.onSolveChange(this.isSolved());
      this.next();
    };

    if (item.instant) return finish();
    const duration = item.duration ?? 180;
    const t0 = performance.now();
    const tick = (now) => {
      const p = Math.min((now - t0) / duration, 1);
      this.pivot.rotation[def.axis] = def.angle * (1 - Math.pow(1 - p, 3));
      p < 1 ? requestAnimationFrame(tick) : finish();
    };
    requestAnimationFrame(tick);
  }

  undo() { if (!this.animating && this.history.length) { const m = this.history.pop(); this.redoStack.push(m); this.queueMove(inv(m), { record:false, isUndo:true, duration:140 }); } }
  redo() { if (!this.animating && this.redoStack.length) { const m = this.redoStack.pop(); this.history.push(m); this.queueMove(m, { record:false, isRedo:true, duration:140 }); } }

  scramble(n = 16) {
    const keys = Object.keys(MOVES);
    let prev = '';
    for (let i = 0; i < n; i++) {
      let m; do { m = keys[Math.floor(Math.random() * keys.length)]; } while (m[0] === prev);
      prev = m[0];
      this.queueMove(m, { instant: true, record: false, silent: i < n - 1 });
    }
    this.history = []; this.redoStack = [];
    this.onMove(null, this.history);
  }

  reset() { this.build(); this.onMove(null, this.history); this.onSolveChange(true); }

  isSolved() {
    return this.cubies.every(c => {
      const h = c.userData.home;
      return Math.round(c.position.x) === h.x && Math.round(c.position.y) === h.y && Math.round(c.position.z) === h.z && Math.abs(c.quaternion.w) >= 0.999;
    });
  }

  bindDrag() {
    if (!this.interactive) return;
    const el = this.renderer.domElement;
    let drag = false, lx = 0, ly = 0;
    el.addEventListener('pointerdown', e => { drag = true; lx = e.clientX; ly = e.clientY; });
    window.addEventListener('pointermove', e => { if (!drag) return; this.root.rotation.y += (e.clientX - lx) * 0.009; this.root.rotation.x += (e.clientY - ly) * 0.009; lx = e.clientX; ly = e.clientY; });
    window.addEventListener('pointerup', () => { drag = false; });
  }

  loop() {
    requestAnimationFrame(() => this.loop());
    if (this.autoSpin) { this.root.rotation.y += 0.008; this.root.rotation.x += 0.003; }
    this.renderer.render(this.scene, this.camera);
  }
}
