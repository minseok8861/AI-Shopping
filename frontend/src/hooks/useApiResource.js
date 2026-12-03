import { useEffect, useState } from 'react';
import { requestJson } from '../lib/api.js';

export function useApiResource(path) {
  const [revision, setRevision] = useState(0);
  const [result, setResult] = useState(null);
  const key = `${path}:${revision}`;
  useEffect(() => {
    const controller = new AbortController();
    requestJson(path, { signal: controller.signal })
      .then((data) => { if (!controller.signal.aborted) setResult({ key, data, error: null }); })
      .catch((error) => { if (!controller.signal.aborted) setResult({ key, data: null, error }); });
    return () => controller.abort();
  }, [path, key]);
  const current = result?.key === key ? result : null;
  return { data: current?.data, error: current?.error, loading: !current, retry: () => setRevision((value) => value + 1) };
}
