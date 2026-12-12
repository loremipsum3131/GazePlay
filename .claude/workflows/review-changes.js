export const meta = {
  name: 'review-changes',
  description: 'Revue multi-dimensions du diff courant (correction, cycle de vie JavaFX, regard, sécurité, build) avec vérification adversariale de chaque constat',
  whenToUse: 'Revue approfondie avant merge d\'une grosse PR ou avant release. args: { base?: "refonte/v2-socle" }',
  phases: [
    { title: 'Cadrage', detail: 'fichiers modifiés et dimensions pertinentes' },
    { title: 'Revue', detail: 'un relecteur spécialisé par dimension' },
    { title: 'Vérification', detail: '2 sceptiques par constat, majorité requise' },
  ],
}

const base = (args && args.base) || 'refonte/v2-socle'

const SCOPE_SCHEMA = {
  type: 'object',
  properties: {
    files: { type: 'array', items: { type: 'string' } },
    touchesJava: { type: 'boolean' },
    touchesGaze: { type: 'boolean' },
    touchesBuildOrSecurity: { type: 'boolean' },
    touchesAssets: { type: 'boolean' },
  },
  required: ['files', 'touchesJava', 'touchesGaze', 'touchesBuildOrSecurity', 'touchesAssets'],
}

const FINDINGS_SCHEMA = {
  type: 'object',
  properties: {
    findings: {
      type: 'array',
      items: {
        type: 'object',
        properties: {
          severity: { type: 'string', enum: ['BLOQUANT', 'MAJEUR', 'MINEUR'] },
          file: { type: 'string' },
          line: { type: 'integer' },
          summary: { type: 'string' },
          scenario: { type: 'string' },
          fix: { type: 'string' },
        },
        required: ['severity', 'file', 'summary', 'scenario'],
      },
    },
  },
  required: ['findings'],
}

const VERDICT_SCHEMA = {
  type: 'object',
  properties: { refuted: { type: 'boolean' }, reason: { type: 'string' } },
  required: ['refuted', 'reason'],
}

phase('Cadrage')
const scope = await agent(
  `Dans le dépôt GazePlay, liste les fichiers modifiés par \`git diff --name-only ${base}...HEAD\` (plus les fichiers non commités de \`git status --porcelain\`). ` +
  `Indique si le changement touche : du Java ; la chaîne du regard (gaze, GazeEvent, devicemanager, natifs Tobii, EYE_TRACKER, lancement des jeux) ; ` +
  `le build/CI/sécurité (gradle, .github, scripts de lancement, dépendances, accès fichiers/réseau/processus) ; des ressources (images/sons).`,
  { label: 'cadrage', schema: SCOPE_SCHEMA, effort: 'low' },
)

if (!scope || scope.files.length === 0) {
  log('Aucun changement à relire.')
  return { base, confirmed: [], dropped: [] }
}
log(`${scope.files.length} fichiers modifiés par rapport à ${base}`)

const common =
  `Relis UNIQUEMENT le diff \`git diff ${base}...HEAD\` (et les changements non commités) du dépôt GazePlay, en lisant le contexte autour de chaque hunk. ` +
  `Ne signale que des problèmes introduits ou aggravés par ce diff, avec un scénario concret. Fichiers : ${scope.files.join(', ')}.`

const DIMENSIONS = [
  scope.touchesJava && { key: 'correction', agentType: 'java-reviewer', prompt: `${common} Dimension : correction (bugs, NPE, exceptions avalées, logique).` },
  scope.touchesJava && { key: 'cycle-de-vie', agentType: 'java-reviewer', prompt: `${common} Dimension : thread JavaFX et cycle de vie (listeners/animations/MediaPlayer/images non libérés, travail bloquant sur le thread FX).` },
  scope.touchesGaze && { key: 'regard', agentType: 'gaze-compat-guardian', prompt: `${common} Dimension : compatibilité eye-tracker selon docs/refonte/GAZE-COMPAT.md. Chaque risque de régression = un constat.` },
  scope.touchesBuildOrSecurity && { key: 'securite', agentType: 'security-auditor', prompt: `${common} Dimension : sécurité (chaîne d'approvisionnement, CI, natifs, processus, fichiers, réseau, données).` },
  scope.touchesBuildOrSecurity && { key: 'build', agentType: 'build-engineer', prompt: `${common} Dimension : build et packaging multi-OS (reproductibilité, versions figées, jpackage Windows/Linux/macOS). LECTURE SEULE : ne modifie aucun fichier.` },
  scope.touchesAssets && { key: 'assets', agentType: 'asset-optimizer', prompt: `${common} Dimension : poids et format des ressources ajoutées/modifiées (formats JavaFX, tailles). LECTURE SEULE : ne modifie aucun fichier, rapporte seulement.` },
].filter(Boolean)

const skipped = ['correction', 'cycle-de-vie', 'regard', 'securite', 'build', 'assets'].filter(k => !DIMENSIONS.some(d => d.key === k))
if (skipped.length) log(`Dimensions non concernées par ce diff : ${skipped.join(', ')}`)

const results = await pipeline(
  DIMENSIONS,
  d => agent(d.prompt, { label: `revue:${d.key}`, phase: 'Revue', agentType: d.agentType, schema: FINDINGS_SCHEMA }),
  (review, d) => parallel((review ? review.findings : []).map(f => () =>
    parallel([0, 1].map(i => () => agent(
      `Tu es sceptique (vérificateur ${i + 1}). Essaie de RÉFUTER ce constat de revue sur le dépôt GazePlay en lisant le code réel ` +
      `(${f.file}${f.line ? ':' + f.line : ''}) et le diff \`git diff ${base}...HEAD\`.\n` +
      `Constat [${f.severity}] : ${f.summary}\nScénario : ${f.scenario}\n` +
      `refuted=true si le scénario est impossible, déjà géré ailleurs, hors du diff, ou si tu n'es pas sûr.`,
      { label: `verif:${d.key}:${f.file}`, phase: 'Vérification', schema: VERDICT_SCHEMA, effort: 'medium' },
    ))).then(votes => {
      const valid = votes.filter(Boolean)
      const upheld = valid.filter(v => !v.refuted).length
      return { ...f, dimension: d.key, upheld: upheld >= 2, reasons: valid.map(v => v.reason) }
    }),
  )),
)

const all = results.flat().filter(Boolean)
const order = { BLOQUANT: 0, MAJEUR: 1, MINEUR: 2 }
const confirmed = all.filter(f => f.upheld).sort((a, b) => order[a.severity] - order[b.severity])
const dropped = all.filter(f => !f.upheld)
log(`${confirmed.length} constats confirmés, ${dropped.length} écartés par la vérification`)

const verdict = confirmed.some(f => f.severity === 'BLOQUANT') ? 'À REPRENDRE'
  : confirmed.some(f => f.severity === 'MAJEUR') ? 'PRÊT AVEC RÉSERVES' : 'PRÊT'

return { base, verdict, confirmed, dropped: dropped.map(f => ({ dimension: f.dimension, file: f.file, summary: f.summary })) }
