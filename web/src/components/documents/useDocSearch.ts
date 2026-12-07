/* Estado da busca de documentos assinados (filtros, resultado e seleção ficam enquanto a página estiver aberta) */

import { useCallback, useEffect, useState } from "react";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { download } from "../ppe/files";
import { batchFilter, searchQuery } from "../../utils/documents/format";
import type { DocFilters, Match, SearchResult } from "../../model/documents";
import { documentFilters, searchDocuments } from "../../service/documents";

/** filtros da busca (nomes dos parâmetros de GET /api/documents/search) */
export const FILTER0 = {
  person: "",
  companyId: "",
  departmentId: "",
  jobTitleId: "",
  document: "",
  status: "signed",
  source: "",
  from: "",
  to: "",
};
// filtros, resultado e seleção ficam enquanto a página estiver aberta
const searchMemo: {
  f: typeof FILTER0;
  itens: Match[] | null;
  mais: boolean;
  sel: number[];
  pend: boolean;
} = { f: { ...FILTER0 }, itens: null, mais: false, sel: [], pend: false };

/** busca e download em lote dos documentos */
export function useDocSearch() {
  const toast = useToast();
  const [options, setOptions] = useState<DocFilters | null>(null);
  const [f, setF] = useState(searchMemo.f);
  const [res, setRes] = useState<{ itens: Match[] | null; mais: boolean }>({
    itens: searchMemo.itens,
    mais: searchMemo.mais,
  });
  const [sel, setSel] = useState<Set<number>>(new Set(searchMemo.sel));
  const [pendingItem, setPendingItem] = useState(searchMemo.pend);
  const [searching, setSearching] = useState(false);
  const [downloading, setDownloading] = useState(false);
  const [error, setError] = useState("");
  useEffect(() => {
    searchMemo.f = f;
    searchMemo.sel = [...sel];
    searchMemo.pend = pendingItem;
  }, [f, sel, pendingItem]);
  useEffect(() => {
    documentFilters<DocFilters>()
      .then(setOptions)
      .catch(() => setOptions({ companies: [], departments: [], jobTitles: [] }));
  }, []);
  const doSearch = useCallback(async (filter: typeof FILTER0) => {
    setSearching(true);
    setError("");
    try {
      const qs = searchQuery(filter);
      const d = await searchDocuments<SearchResult>(qs);
      searchMemo.itens = d.items ?? [];
      searchMemo.mais = !!d.more;
      setRes({ itens: d.items ?? [], mais: !!d.more });
      setSel(
        (s) => new Set([...s].filter((a) => (d.items ?? []).some((x) => x.signatureId === a))),
      );
    } catch (e) {
      setError(errorText(e));
    } finally {
      setSearching(false);
    }
  }, []);
  useEffect(() => {
    if (searchMemo.itens === null) {
      const t = setTimeout(() => void doSearch(searchMemo.f), 0);
      return () => clearTimeout(t);
    }
  }, [doSearch]);
  /** ZIP dos selecionados (signatureIds) ou de tudo que o filtro acha (filter) */
  async function batch(body: { signatureIds: number[] } | { filter: typeof FILTER0 }) {
    setDownloading(true);
    toast("Montando o arquivo ZIP…");
    try {
      const target =
        "filter" in body
          ? { filter: batchFilter(body.filter) }
          : { signatureIds: body.signatureIds };
      await download("/api/documents/batch", "documentos.zip", {
        ...target,
        includePending: pendingItem,
      });
      toast("ZIP baixado.");
    } catch (e) {
      toast(errorText(e), "erro");
    } finally {
      setDownloading(false);
    }
  }
  return {
    toast,
    options,
    f,
    setF,
    res,
    sel,
    setSel,
    pendingItem,
    setPendingItem,
    searching,
    downloading,
    error,
    doSearch,
    batch,
  };
}
