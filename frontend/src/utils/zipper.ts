import { zipSync } from 'fflate';

// Convert File[] dropped from a directory picker to a zip Uint8Array
export async function zipDirectoryFiles(files: File[]): Promise<Uint8Array> {
  const entries: Record<string, Uint8Array> = {};
  // Some browsers provide webkitRelativePath to preserve folder structure
  for (const file of files) {
    const path = (file as any).webkitRelativePath || file.name;
    if (shouldIgnore(path)) continue;
    const arrayBuffer = await file.arrayBuffer();
    entries[path] = new Uint8Array(arrayBuffer);
  }
  const zipped = zipSync(entries, { level: 6 });
  return zipped;
}

const IGNORED_DIRS = [
  'node_modules/', '.git/', 'dist/', 'build/', '.next/', 'out/', 'target/', 'vendor/', '__pycache__/', '.venv/', '.idea/', '.vscode/'
];

function shouldIgnore(path: string): boolean {
  const normalized = path.replace(/\\/g, '/');
  return IGNORED_DIRS.some(dir => normalized.includes(`/${dir}`) || normalized.startsWith(dir));
}


