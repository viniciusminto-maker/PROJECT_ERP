/** botões da janela: Cancelar + a ação */
export const footer = (onClose: () => void, label: string, onOk: () => void) => (
  <>
    <button className="btn ghost" onClick={onClose}>
      Cancelar
    </button>
    <button className="btn primary" onClick={onOk}>
      {label}
    </button>
  </>
);
