import { useEffect, useState } from "react";

type QueryState<T> =
  { status: "loading" } | { status: "error" } | { status: "ready"; data: T };

export function useResourceQuery<T>(load: () => Promise<T>) {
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
  }, [load]);

  return { state };
}
