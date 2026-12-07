import { useEffect, useState } from "react";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { maskDocument } from "../../utils/registrations/rules";
import {
  companyBody,
  EMPTY_COMPANY,
  maskCaepf,
  maskCno,
  type Company,
  type CompanyListItem,
} from "../../utils/registrations/companies";
import { nextCode, useFieldErrors, useDirty, type Question } from "./shared";
import { companyLogo, getRegistration, saveRegistration } from "../../service/registrations";

/** edição de uma empresa: carrega (com o logo), guarda as mudanças, busca o CEP, lê o logo e salva */
export function useCompanyEditor(
  id: number | null,
  list: CompanyListItem[],
  onSaved: (id: number) => void,
) {
  const toast = useToast();
  const { sujo: dirty, setSujo: setDirty, podeSair: canLeave } = useDirty();
  const errors = useFieldErrors();
  const [e, setE] = useState<Company | null>(
    id ? null : { ...EMPTY_COMPANY, code: nextCode(list) },
  );
  const [logo, setLogo] = useState<{
    url: string | null;
    changed: boolean;
    base64?: string | null;
  }>({ url: null, changed: false });
  const [question, setQuestion] = useState<Question | null>(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!id) return;
    let url = "";
    getRegistration<Company>("companies", id)
      .then((x) => {
        setE({
          ...x,
          document: maskDocument(String(x.documentType ?? "CNPJ"), String(x.document ?? "")).texto,
          caepf: maskCaepf(String(x.caepf ?? "")),
          cno: maskCno(String(x.cno ?? "")),
          zipCode: String(x.zipCode ?? "").replace(/^(\d{5})(\d{3})$/, "$1-$2"),
          periodStart: x.periodStart ?? "",
          periodEnd: x.periodEnd ?? "",
        });
        if (x.hasLogo)
          companyLogo(id)
            .then((rr) => rr.blob())
            .then((b) => {
              url = URL.createObjectURL(b);
              setLogo({ url, changed: false });
            })
            .catch(() => {});
      })
      .catch((err: unknown) => toast(errorText(err), "erro"));
    return () => {
      if (url) URL.revokeObjectURL(url);
    };
  }, [id, toast]);
  const s = (k: string) => String(e?.[k] ?? "");
  const change = (k: string, v: string | boolean) => {
    // cidade/UF digitadas: a API procura a cidade pelo nome (o cityId carregado deixa de valer)
    setE((x) =>
      x ? { ...x, [k]: v, ...(k === "city" || k === "state" ? { cityId: null } : {}) } : x,
    );
    setDirty(true);
  };
  async function postalCode(v: string) {
    const d = v.replace(/\D/g, "").slice(0, 8);
    change("zipCode", d.length > 5 ? d.slice(0, 5) + "-" + d.slice(5) : d);
    if (d.length !== 8) return;
    try {
      const j = (await (await fetch(`https://viacep.com.br/ws/${d}/json/`)).json()) as {
        erro?: boolean;
        logradouro?: string;
        bairro?: string;
        localidade?: string;
        uf?: string;
      };
      if (j.erro) return toast("CEP não encontrado. Preencha o endereço manualmente.", "erro");
      setE((x) =>
        x
          ? {
              ...x,
              address: j.logradouro || x.address,
              district: j.bairro || x.district,
              city: (j.localidade ?? "").toUpperCase(),
              cityId: null,
              state: j.uf ?? "",
            }
          : x,
      );
    } catch {
      toast("Sem internet para buscar o CEP. Preencha manualmente.", "erro");
    }
  }
  function readLogo(f: File | undefined) {
    if (!f) return;
    if (!/image\/(png|jpeg)/.test(f.type)) return toast("Escolha uma imagem JPG ou PNG.", "erro");
    if (f.size > 5 * 1024 * 1024) return toast("A imagem deve ter no máximo 5 MB.", "erro");
    const rd = new FileReader();
    rd.onload = () => {
      setLogo({ url: String(rd.result), changed: true, base64: String(rd.result) });
      setDirty(true);
    };
    rd.readAsDataURL(f);
  }
  async function save() {
    if (!e) return;
    setSaving(true);
    errors.limpar();
    try {
      const body = companyBody(e, logo);
      const r = await saveRegistration<{ id: number; message?: string; warning?: string | null }>(
        "companies",
        id,
        body,
      );
      setDirty(false);
      toast(r.message ?? "Salvo.");
      if (r.warning) setTimeout(() => toast(r.warning ?? "", "erro"), 1500);
      onSaved(r.id);
    } catch (err) {
      errors.mostrar(err);
    } finally {
      setSaving(false);
    }
  }
  return {
    toast,
    dirty,
    setDirty,
    canLeave,
    errors,
    e,
    logo,
    setLogo,
    question,
    setQuestion,
    saving,
    s,
    change,
    postalCode,
    readLogo,
    save,
  };
}
