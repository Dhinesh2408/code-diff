import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { useDropzone } from 'react-dropzone';
import axios from 'axios';
import { zipDirectoryFiles } from '../utils/zipper';
import { DiffViewer } from './DiffViewer';
import { AuthBox } from './AuthBox';

type DiffResult = {
  structureDiff: Array<{ path: string; status: 'added' | 'removed' | 'modified' | 'unchanged'; type: 'file' | 'dir' }>; 
  fileDiffs: Array<{ path: string; status: 'added' | 'removed' | 'modified' | 'unchanged'; diff?: string }>;
};

export const App: React.FC = () => {
  const [leftFiles, setLeftFiles] = useState<File[]>([]);
  const [rightFiles, setRightFiles] = useState<File[]>([]);
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState<DiffResult | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [theme, setTheme] = useState<string>(() => localStorage.getItem('theme') || 'dark');

  const onDropLeft = useCallback((accepted: File[]) => {
    setLeftFiles(accepted);
  }, []);

  const onDropRight = useCallback((accepted: File[]) => {
    setRightFiles(accepted);
  }, []);

  const leftDrop = useDropzone({ onDrop: onDropLeft, noClick: false, noKeyboard: true, multiple: true });
  const rightDrop = useDropzone({ onDrop: onDropRight, noClick: false, noKeyboard: true, multiple: true });

  const canCompare = useMemo(() => leftFiles.length > 0 && rightFiles.length > 0, [leftFiles, rightFiles]);

  useEffect(() => {
    document.documentElement.setAttribute('data-theme', theme);
    localStorage.setItem('theme', theme);
  }, [theme]);

  const handleCompare = useCallback(async () => {
    try {
      setError(null);
      setLoading(true);
      setResult(null);
      const [leftZip, rightZip] = await Promise.all([
        zipDirectoryFiles(leftFiles),
        zipDirectoryFiles(rightFiles),
      ]);

      const form = new FormData();
      form.append('left', new Blob([leftZip], { type: 'application/zip' }), 'left.zip');
      form.append('right', new Blob([rightZip], { type: 'application/zip' }), 'right.zip');

      const token = localStorage.getItem('token');
      const { data } = await axios.post<DiffResult>('/api/compare', form, {
        headers: { 'Content-Type': 'multipart/form-data' },
        ...(token ? { headers: { 'Content-Type': 'multipart/form-data', Authorization: `Bearer ${token}` } } : {}),
        maxBodyLength: Infinity,
      });
      setResult(data);
    } catch (e: any) {
      setError(e?.message || 'Compare failed');
    } finally {
      setLoading(false);
    }
  }, [leftFiles, rightFiles]);

  return (
    <div className="container">
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
        <h1>Project Differ</h1>
        <div>
          <label style={{ marginRight: 8 }}>Theme</label>
          <select value={theme} onChange={(e) => setTheme(e.target.value)}>
            <option value="dark">Dark</option>
            <option value="light">Light</option>
          </select>
        </div>
      </div>
      <p>Drag and drop two project folders, then click Compare.</p>
      <AuthBox />
      <div className="dropzones">
        <div {...leftDrop.getRootProps({ className: 'dropzone' })}>
          <input {...leftDrop.getInputProps({ webkitdirectory: 'true', directory: 'true' } as any)} />
          <p>Left Project</p>
          <small>{leftFiles.length} items</small>
        </div>
        <div {...rightDrop.getRootProps({ className: 'dropzone' })}>
          <input {...rightDrop.getInputProps({ webkitdirectory: 'true', directory: 'true' } as any)} />
          <p>Right Project</p>
          <small>{rightFiles.length} items</small>
        </div>
      </div>
      <button disabled={!canCompare || loading} onClick={handleCompare} className="primary">
        {loading ? 'Comparing…' : 'Compare'}
      </button>
      {error && <div className="error">{error}</div>}
      {result && <DiffViewer result={result} />}
    </div>
  );
};


