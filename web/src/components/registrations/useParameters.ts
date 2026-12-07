import { useEffect, useState } from "react";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import type { PairList, Screen } from "../../utils/registrations/parameters";
import { listRegistrations } from "../../service/registrations";

/** lista de parâmetros e qual tela (lista, assistente ou editor completo) está aberta */
export function useParameters() {
  const toast = useToast();
  const [items, setItems] = useState<PairList[] | null>(null);
  const [error, setError] = useState("");
  const [screen, setScreen] = useState<Screen>({ t: "lista" });
  const [n, setN] = useState(0);
  useEffect(() => {
    listRegistrations<PairList[]>("parameters")
      .then((r) => setItems(Array.isArray(r) ? r : []))
      .catch((e: unknown) => setError(errorText(e)));
  }, [n]);
  const goBack = () => {
    setScreen({ t: "lista" });
    setN((x) => x + 1);
  };
  const savedNew = (id: number) => {
    setScreen({ t: "simples", id });
    setN((x) => x + 1);
  };
  const openAdvanced = (id: number | null) => {
    if (id) setScreen({ t: "completo", id, duplicar: false });
    else if (items?.[0]) {
      toast("O parâmetro novo começa como cópia do primeiro na tela completa.");
      setScreen({ t: "completo", id: items[0].id, duplicar: true });
    } else toast("Salve o parâmetro pelo assistente; depois abra as configurações avançadas dele.");
  };
  const savedFull = (id: number) => {
    setScreen({ t: "completo", id, duplicar: false });
    setN((x) => x + 1);
  };
  // always possible: the API takes the model (a parameter of the same mode, or any one, even deleted)
  const newItem = () => setScreen({ t: "simples", id: null });
  return { items, error, screen, setScreen, goBack, savedNew, openAdvanced, savedFull, newItem };
}
