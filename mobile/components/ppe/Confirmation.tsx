/*
 * Confirmation of a delivery / return / disposal (like alEntregar in app 2.x):
 *   1. how to confirm: face reading (manager: only this) or the warehouse password (portal user);
 *   2. face: photo of the person (goes on even without a face read) + photo of the item (back camera, optional);
 *   3. finger signature (required).
 * Returns the ready "complete" body (the password goes to the server only online; offline it is checked here).
 */
import { errorMessage } from '@/utils/errors';
import { useState } from 'react';
import { Modal, Text, TextInput, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { verifyOffline, VerifierScope } from '@/storage/localPassword';
import { PhotoModal } from '@/components/face/PhotoModal';
import { Notice, Button, colors, shared, ButtonType } from '@/components/base';
import { SignaturePad } from '@/components/webview/SignaturePad';
import {
  ConfirmationMode,
  WarehouseAccessType,
  type CompleteBody,
  type WarehouseAccess,
} from '@/types/warehouse';

const Step = {
  Choose: 'choose',
  Password: 'password',
  Face: 'face',
  Item: 'item',
  Sign: 'sign',
} as const;
type Step = (typeof Step)[keyof typeof Step] | null;

interface Props {
  open: boolean;
  access: WarehouseAccess;
  name: string;
  title: string;
  photoTitle?: string;
  onClose: (body: CompleteBody | null) => void;
}

/** iOS opens a modal only after the previous one has closed */
const MODAL_SWITCH_DELAY_MS = 400;
const after = (next: () => void) => setTimeout(next, MODAL_SWITCH_DELAY_MS);

export function Confirmation({
  open,
  access,
  name,
  title,
  photoTitle = 'Foto de quem recebe',
  onClose,
}: Props) {
  const [step, setStep] = useState<Step>(null);
  const [partial, setPartial] = useState<Omit<CompleteBody, 'signature'>>({});
  const [password, setPassword] = useState('');
  const [message, setMessage] = useState('');
  const [shown, setShown] = useState(false);

  if (open && !shown) {
    setShown(true);
    setPartial({});
    setPassword('');
    setMessage('');
    setStep(access.type === WarehouseAccessType.Manager ? Step.Face : Step.Choose);
  }
  if (!open && shown) {
    setShown(false);
    setStep(null);
  }

  const goTo = (next: Step) => {
    setStep(null);
    after(() => setStep(next));
  };
  const cancel = (reason = 'Cancelado') => {
    setStep(null);
    setMessage(reason);
    onClose(null);
  };

  async function confirmPassword() {
    if (!password) return setMessage('Digite a senha.');
    if (access.type !== WarehouseAccessType.Portal) return;
    try {
      if (access.token) setPartial({ mode: ConfirmationMode.Password, password });
      else {
        await verifyOffline(VerifierScope.Warehouse, access.login, password);
        setPartial({ mode: ConfirmationMode.Password, passwordCheckedOffline: true });
      }
      setPassword('');
      goTo(Step.Sign);
    } catch (error) {
      setMessage(errorMessage(error));
    }
  }

  return (
    <>
      <Modal
        visible={step === Step.Choose || step === Step.Password}
        transparent
        animationType="slide"
        onRequestClose={() => cancel()}
      >
        <View style={shared.sheetBackdrop}>
          <SafeAreaView edges={['bottom']} style={shared.sheet}>
            <View style={shared.handle} />
            <Text style={{ fontSize: 17, fontWeight: '800', color: colors.title }}>{title}</Text>
            <Text style={shared.sub}>{name}</Text>
            {step === Step.Choose ? (
              <>
                <Button
                  title="Leitura facial"
                  featherIcon="user-check"
                  onPress={() => goTo(Step.Face)}
                />
                <Button
                  title="Senha do almoxarifado"
                  featherIcon="key"
                  type={ButtonType.Outline}
                  onPress={() => setStep(Step.Password)}
                />
              </>
            ) : (
              <>
                <Text style={shared.label}>
                  Senha do usuário do almoxarifado (
                  {access.type === WarehouseAccessType.Portal ? access.login : ''})
                </Text>
                <TextInput
                  style={shared.field}
                  secureTextEntry
                  value={password}
                  onChangeText={setPassword}
                  onSubmitEditing={confirmPassword}
                  autoFocus
                />
                <Notice text={message} />
                <Button title="Confirmar" onPress={confirmPassword} />
              </>
            )}
            <Button title="Cancelar" type={ButtonType.Outline} onPress={() => cancel()} />
          </SafeAreaView>
        </View>
      </Modal>
      <PhotoModal
        open={step === Step.Face}
        title={photoTitle}
        hint={`${name}: olhe para a câmera`}
        free
        onClose={(capture) => {
          if (!capture) return cancel();
          setPartial({ photo: capture.photo, descriptor: capture.descriptor });
          goTo(Step.Item);
        }}
      />
      <PhotoModal
        open={step === Step.Item}
        title="Foto do item (opcional)"
        hint="Mostre o item entregue para a câmera de trás"
        side="environment"
        free
        canSkip
        onClose={(capture, skipped) => {
          if (!capture && !skipped) return cancel();
          if (capture) setPartial((current) => ({ ...current, itemPhoto: capture.photo }));
          goTo(Step.Sign);
        }}
      />
      <SignaturePad
        open={step === Step.Sign}
        title="Assinatura do termo"
        sub={`${name}: assine com o dedo`}
        button="Confirmar"
        onClose={(png) => {
          if (!png) return cancel('Sem a assinatura o termo não é concluído.');
          setStep(null);
          onClose({ ...partial, signature: png });
        }}
      />
    </>
  );
}
