import { useCallback, useEffect, useState } from "react";

export type QueryState<T> =
  { status: "loading" } | { status: "error" } | { status: "ready"; data: T };

export function useResourceQuery<T>(load: () => Promise<T>) {
  const [state, setState] = useState<QueryState<T>>({ status: "loading" });
  const [revision, setRevision] = useState(0);

  const reload = useCallback(() => {
    setRevision((current) => current + 1);
  }, []);

  useEffect(() => {
    let active = true;
    setState({ status: "loading" });
    void load().then(
      (data) => {
        if (active) setState({ status: "ready", data });
      },
      () => {
        if (active) setState({ status: "error" });
      },
    );
    return () => {
      active = false;
    };
  }, [load, revision]);

  return { state, reload };
}
