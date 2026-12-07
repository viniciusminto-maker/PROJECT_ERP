/* Cadastro de pessoa: janelas (câmera, novo item de tabela, tolerância e o aviso "Atenção") */
import { Modal } from "../common/Modal";
import { NEW_ITEMS, newItemField } from "../../utils/persons/person";
import { downscale } from "../../service/faceRecognition";
import { Camera, NewItem, Tolerance } from "./Sections";
import type { PersonState } from "./usePerson";

export function PersonDialogs({ p }: { p: PersonState }) {
  const { camera, setCamera, setPhoto, newItem, setNewItem, toast, loadLookups, change } = p;
  const { tolerance, setTolerance, alertMsg, setAlertMsg } = p;
  return (
    <>
      {camera ? (
        <Camera
          onClose={() => setCamera(false)}
          onPhoto={(d) => {
            setCamera(false);
            downscale(d)
              .then((r) => setPhoto({ dataUrl: r }))
              .catch(() => {});
          }}
        />
      ) : null}
      {newItem ? (
        <NewItem
          type={newItem}
          label={NEW_ITEMS[newItem] ?? newItem}
          onClose={() => setNewItem(null)}
          onCreated={(code) => {
            const field = newItemField(newItem);
            setNewItem(null);
            toast("Criado.");
            void loadLookups().then(() => change(field, code));
          }}
        />
      ) : null}
      {tolerance ? (
        <Tolerance
          type={tolerance.type}
          id={tolerance.id}
          onClose={() => setTolerance(null)}
          onSaved={(code) => {
            const field = tolerance.field;
            setTolerance(null);
            toast("Tolerância salva. Vale para todos que usam essa tolerância.");
            void loadLookups().then(() => change(field, code));
          }}
        />
      ) : null}
      <Modal
        title="Atenção"
        isOpen={!!alertMsg}
        onClose={() => setAlertMsg("")}
        width={440}
        footer={
          <button type="button" className="btn primary" onClick={() => setAlertMsg("")}>
            Entendi
          </button>
        }
      >
        <p style={{ margin: 0, whiteSpace: "pre-line" }}>{alertMsg}</p>
      </Modal>
    </>
  );
}
