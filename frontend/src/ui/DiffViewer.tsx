import React, { useMemo, useState } from 'react';
import { Diff, diffLines } from 'diff';

type DiffResult = {
  structureDiff: Array<{ path: string; status: 'added' | 'removed' | 'modified' | 'unchanged'; type: 'file' | 'dir' }>; 
  fileDiffs: Array<{ path: string; status: 'added' | 'removed' | 'modified' | 'unchanged'; diff?: string }>;
};

const statusColor: Record<string, string> = {
  added: '#1a7f37',
  removed: '#d1242f',
  modified: '#9a6700',
  unchanged: '#57606a'
};

export const DiffViewer: React.FC<{ result: DiffResult }> = ({ result }) => {
  const [selectedPath, setSelectedPath] = useState<string | null>(null);
  const selected = useMemo(() => result.fileDiffs.find(f => f.path === selectedPath) || null, [selectedPath, result]);

  const renderSideBySide = (left?: string, right?: string) => {
    if (left == null || right == null) return null;
    const parts = diffLines(left, right);
    return (
      <div className="sbs">
        <div className="col">
          {parts.map((p, idx) => (
            <pre key={idx} className={p.added ? 'empty' : p.removed ? 'del' : 'ctx'}>{p.added ? '' : p.value}</pre>
          ))}
        </div>
        <div className="col">
          {parts.map((p, idx) => (
            <pre key={idx} className={p.removed ? 'empty' : p.added ? 'add' : 'ctx'}>{p.removed ? '' : p.value}</pre>
          ))}
        </div>
      </div>
    );
  };

  return (
    <div className="diff-viewer">
      <div className="layout">
        <div className="panel left">
          <h2>Structure</h2>
          <ul className="tree">
            {result.structureDiff.map((i) => (
              <li key={i.path} className={`node ${i.status}`} onClick={() => setSelectedPath(i.path)}>
                <span className="badge" style={{ background: statusColor[i.status] }}>{i.status}</span>
                {i.type === 'dir' ? '📁' : '📄'} {i.path}
              </li>
            ))}
          </ul>
        </div>
        <div className="panel right">
          <h2>Details</h2>
          {!selected && <div className="muted">Select a file from the left to view diff.</div>}
          {selected && (
            <div>
              <div className="file-header">
                <span className="badge" style={{ background: statusColor[selected.status] }}>{selected.status}</span>
                <span className="path">{selected.path}</span>
              </div>
              {selected.diff && (
                <details open>
                  <summary>Unified diff</summary>
                  <pre className="code-block">{selected.diff}</pre>
                </details>
              )}
              {renderSideBySide((selected as any).leftContent, (selected as any).rightContent)}
            </div>
          )}
        </div>
      </div>
    </div>
  );
};


