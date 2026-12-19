const KEY = 'cube_master_offline_v1';
const base = { xp: 0, level: 1, totalSolves: 0, bestTime: null, lastMoves: 0 };
export function loadProgress() {
  try { return { ...base, ...JSON.parse(localStorage.getItem(KEY) || '{}') }; } catch { return { ...base }; }
}
export function addSolveXP(data, timeMs, moves) {
  data.totalSolves += 1;
  data.lastMoves = moves;
  if (data.bestTime === null || timeMs < data.bestTime) data.bestTime = timeMs;
  data.xp += 100;
  data.level = Math.floor(data.xp / 250) + 1;
  try { localStorage.setItem(KEY, JSON.stringify(data)); } catch {}
  return data;
}
