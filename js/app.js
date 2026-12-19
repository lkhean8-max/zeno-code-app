import { RubiksCube3D } from './cube.js';
import { GameTimer } from './timer.js';
import { loadProgress, addSolveXP } from './storage.js';

let progress = loadProgress(), scrambled = false, playCube = null, previewCube = null;
const $ = id => document.getElementById(id);
const timer = new GameTimer(ms => { $('play-timer').textContent = GameTimer.format(ms); });

const refreshStats = () => {
  $('hdr-level').textContent = progress.level; $('hdr-xp').textContent = progress.xp;
  $('stat-solves').textContent = progress.totalSolves;
  $('stat-best').textContent = progress.bestTime !== null ? GameTimer.format(progress.bestTime) : '--:--';
  $('stat-moves').textContent = progress.lastMoves;
};

const initCubes = () => {
  if ($('dashboard-cube-preview') && !previewCube) { previewCube = new RubiksCube3D($('dashboard-cube-preview'), { interactive:false, autoSpin:true }); previewCube.scramble(6); }
  if ($('cube-stage') && !playCube) {
    playCube = new RubiksCube3D($('cube-stage'), {
      interactive:true,
      onMove: (_, h) => { $('play-moves').textContent = h.length; $('move-history').textContent = h.length ? h.slice(-14).join(' ') : '—'; if (scrambled && !timer.running && h.length) timer.start(); },
      onSolveChange: solved => {
        const st = $('play-state');
        if (solved) {
          st.textContent = 'SOLVED'; st.className = 'hud-val state-solved';
          if (scrambled) {
            const elapsed = timer.stop(), moves = playCube.history.length; scrambled = false;
            progress = addSolveXP(progress, elapsed, moves); refreshStats();
            $('win-time').textContent = GameTimer.format(elapsed); $('win-moves').textContent = moves;
            $('solved-banner').classList.remove('hidden');
          }
        } else { st.textContent = 'ACTIVE'; st.className = 'hud-val state-scrambled'; }
      }
    });
  }
};

const showView = v => {
  document.querySelectorAll('.view').forEach(x => x.classList.remove('active'));
  $(`view-${v}`)?.classList.add('active');
  document.querySelectorAll('.nav-btn').forEach(b => b.classList.toggle('active', b.dataset.nav === v));
  if (v === 'play') setTimeout(() => { initCubes(); playCube?.resizeHandler?.(); }, 40);
};

document.querySelectorAll('[data-nav]').forEach(el => el.addEventListener('click', () => showView(el.dataset.nav)));
document.querySelectorAll('.move-btn').forEach(b => b.addEventListener('click', () => playCube?.queueMove(b.dataset.move)));
$('btn-scramble').addEventListener('click', () => { $('solved-banner').classList.add('hidden'); timer.reset(); scrambled = true; playCube?.scramble(18); $('play-moves').textContent = '0'; $('move-history').textContent = '—'; });
$('btn-play-again').addEventListener('click', () => $('btn-scramble').click());
$('btn-undo').addEventListener('click', () => playCube?.undo());
$('btn-redo').addEventListener('click', () => playCube?.redo());
$('btn-reset').addEventListener('click', () => { $('solved-banner').classList.add('hidden'); timer.reset(); scrambled = false; playCube?.reset(); });
window.addEventListener('keydown', e => { const k = e.key.toUpperCase(); if (['U','D','L','R','F','B'].includes(k)) playCube?.queueMove(e.shiftKey ? `${k}'` : k); });

refreshStats(); initCubes();
setTimeout(() => $('loading-screen').classList.add('done'), 400);
