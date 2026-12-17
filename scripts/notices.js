// Reads `cargo metadata` on stdin; prints each crate linked into the library with its licence files.
'use strict';
const fs = require('node:fs');
const path = require('node:path');

const metadata = JSON.parse(fs.readFileSync(0, 'utf8'));
const byId = new Map(metadata.packages.map((p) => [p.id, p]));
const nodes = new Map(metadata.resolve.nodes.map((n) => [n.id, n]));

// Normal dependencies only: build, dev and proc-macro crates are not linked into the library.
const linked = new Set();
const walk = (id) => {
  for (const dep of nodes.get(id).deps) {
    const normal = dep.dep_kinds.some((k) => k.kind === null);
    const macro = byId.get(dep.pkg).targets.some((t) => t.kind.includes('proc-macro'));
    if (normal && !macro && !linked.has(dep.pkg)) {
      linked.add(dep.pkg);
      walk(dep.pkg);
    }
  }
};
walk(metadata.resolve.root);

const out = [
  'Third-party software linked into libandroid_spake2.so, besides the Rust standard library (MIT OR Apache-2.0).',
];
for (const p of [...linked].map((id) => byId.get(id)).sort((a, b) => a.name.localeCompare(b.name))) {
  const folder = path.dirname(p.manifest_path);
  out.push('', '='.repeat(80), `${p.name} ${p.version} (${p.license})`, '='.repeat(80));
  for (const name of fs.readdirSync(folder).filter((f) => /^(licen[cs]e|copying|notice)/i.test(f)).sort()) {
    out.push('', `--- ${name}`, fs.readFileSync(path.join(folder, name), 'utf8').replace(/\r\n/g, '\n').trimEnd());
  }
}
process.stdout.write(out.join('\n'));
