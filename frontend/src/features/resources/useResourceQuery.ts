import { useEffect, useState } from "react";

type QueryState<T> =
  { status: "loading" } | { status: "error" } | { status: "ready"; data: T };

export function useResourceQuery<T>(load: () => Promise<T>) {
  const [attempt, setAttempt] = useState(0);
  const [state, setState] = useState<QueryState<T>>({ status: "loading" });

  useEffect(() => {
    let active = true;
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
  }, [load, attempt]);

  function retry() {
    setState({ status: "loading" });
    setAttempt((value) => value + 1);
  }

  return { state, retry };
}
