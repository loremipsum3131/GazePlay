export const meta = {
  name: 'port-games',
  description: 'Porte une liste de jeux v1 vers le SDK v2 : portage + optimisation des assets en worktree isolé, puis revue indépendante ; ne fusionne rien',
  whenToUse: 'Phase 4 de la ROADMAP. args: { packages: ["moles", "ninja"], base?: "refonte/v2-socle", reference?: "bubbles" }',
  phases: [
    { title: 'Portage', detail: 'game-porter dans un worktree, une branche refonte/port-<jeu> par jeu' },
    { title: 'Revue', detail: 'java-reviewer + gaze-compat-guardian sur la branche produite' },
  ],
}

const packages = (args && args.packages) || []
const base = (args && args.base) || 'refonte/v2-socle'
const reference = (args && args.reference) || 'bubbles'

if (!Array.isArray(packages) || packages.length === 0) {
  log('Aucun jeu fourni : passer args.packages (ex. ["moles", "ninja"]).')
  return { ported: [] }
}

const PORT_SCHEMA = {
  type: 'object',
  properties: {
    gameIds: { type: 'array', items: { type: 'string' } },
    branch: { type: 'string' },
    committed: { type: 'boolean' },
    checkPassed: { type: 'boolean' },
    assetsBytesBefore: { type: 'integer' },
    assetsBytesAfter: { type: 'integer' },
    behaviourDeviations: { type: 'array', items: { type: 'string' } },
    blockers: { type: 'array', items: { type: 'string' } },
  },
  required: ['gameIds', 'branch', 'committed', 'checkPassed', 'behaviourDeviations', 'blockers'],
}

const REVIEW_SCHEMA = {
  type: 'object',
  properties: {
    verdict: { type: 'string', enum: ['OK', 'RISQUE', 'BLOQUANT'] },
    findings: { type: 'array', items: { type: 'string' } },
  },
  required: ['verdict', 'findings'],
}

const results = await pipeline(
  packages,
  pkg => agent(
    `Porte le package hérité \`net.gazeplay.games.${pkg}\` vers le SDK v2 en suivant ta procédure et le skill port-game. ` +
    `Jeu de référence déjà porté : games/${reference}. Base : ${base}.\n` +
    `1. Crée la branche \`refonte/port-${pkg}\` depuis ${base} dans ton worktree.\n` +
    `2. Porte le jeu (comportement STRICTEMENT identique), puis optimise ses ressources selon .claude/agents/asset-optimizer.md ` +
    `(formats JavaFX uniquement, mise à jour des références) et mesure le poids avant/après.\n` +
    `3. Lance \`./gradlew :games:<id>:check\`.\n` +
    `4. Commite sur la branche (message \`game(${pkg}): portage vers le SDK v2\`). Ne pousse pas, ne fusionne pas.\n` +
    `Si un pré-requis manque (SDK absent, API insuffisante), arrête-toi et liste-le dans blockers sans contourner.`,
    { label: `port:${pkg}`, phase: 'Portage', agentType: 'game-porter', isolation: 'worktree', schema: PORT_SCHEMA },
  ),
  (port, pkg) => {
    if (!port || !port.committed) return { pkg, port, reviews: [], skipped: true }
    const target = `la branche ${port.branch} (diff : \`git diff ${base}...${port.branch}\`, lecture via git show, sans checkout)`
    return parallel([
      () => agent(`Relis ${target} : portage du jeu ${pkg}. Vérifie en plus qu'aucun comportement ne change par rapport à l'ancien code supprimé.`,
        { label: `revue:${pkg}`, phase: 'Revue', agentType: 'java-reviewer', schema: REVIEW_SCHEMA }),
      () => agent(`Vérifie la compatibilité regard de ${target} : usage exclusif de ctx.gaze(), sémantique dwell/enter/exit identique à l'ancien jeu.`,
        { label: `regard:${pkg}`, phase: 'Revue', agentType: 'gaze-compat-guardian', schema: REVIEW_SCHEMA }),
    ]).then(reviews => ({ pkg, port, reviews: reviews.filter(Boolean), skipped: false }))
  },
)

const summary = results.filter(Boolean).map(r => {
  const worst = r.reviews.some(v => v.verdict === 'BLOQUANT') ? 'BLOQUANT'
    : r.reviews.some(v => v.verdict === 'RISQUE') ? 'RISQUE' : (r.skipped ? 'NON PORTÉ' : 'OK')
  return {
    pkg: r.pkg,
    branch: r.port && r.port.branch,
    checkPassed: r.port && r.port.checkPassed,
    assets: r.port && r.port.assetsBytesBefore ? `${r.port.assetsBytesBefore} -> ${r.port.assetsBytesAfter}` : null,
    deviations: r.port ? r.port.behaviourDeviations : [],
    blockers: r.port ? r.port.blockers : ['agent de portage interrompu'],
    verdict: worst,
    findings: r.reviews.flatMap(v => v.findings),
  }
})
const failed = packages.filter(p => !summary.some(s => s.pkg === p))
if (failed.length) log(`Jeux sans résultat (agent interrompu) : ${failed.join(', ')}`)
return { base, summary, failed }
