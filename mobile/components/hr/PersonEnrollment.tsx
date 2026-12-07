/* An employee's photo: camera with the poses, review, save (or queue), remove. */
import { Image, Modal, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { FaceEngine } from '@/components/face/FaceEngine';
import { Notice, Button, Card, colors, shared, ButtonType } from '@/components/base';
import { useHrFaceCapture } from '@/hooks/useHrFaceCapture';
import { type HrPerson, type ManagerSession } from '@/utils/hr';
import { Thumbnail } from './Thumbnail';
import { styles } from './styles';

export function PersonEnrollment({
  person: p,
  session,
  onClose,
}: {
  person: HrPerson;
  session: ManagerSession;
  onClose: (changed: boolean) => void;
}) {
  const {
    engine,
    pk,
    camera,
    setCamera,
    setReady,
    ready,
    progress,
    result,
    setResult,
    msg,
    busy,
    similar,
    setSimilar,
    openCamera,
    takePhoto,
    save,
    remove,
  } = useHrFaceCapture(p, session, onClose);

  return (
    <Modal visible animationType="slide" onRequestClose={() => onClose(false)}>
      {camera ? (
        <View style={{ flex: 1, backgroundColor: '#000' }}>
          <FaceEngine ref={engine} active={false} side={camera} onReady={() => setReady(true)} />
          <SafeAreaView style={styles.camTop} edges={['top']}>
            <Text style={{ color: '#fff', fontSize: 17, fontWeight: '800' }}>{p.name}</Text>
            <Text style={{ color: '#E5E7EB', fontSize: 15 }}>
              {progress || msg || 'Centralize o rosto e toque no botão; depois siga as poses'}
            </Text>
          </SafeAreaView>
          <SafeAreaView style={styles.camBottom} edges={['bottom']}>
            <Button
              title={busy ? 'Siga as poses…' : 'Fotografar'}
              onPress={takePhoto}
              busy={busy}
              disabled={!ready}
            />
            <Button
              title="Cancelar"
              type={ButtonType.Outline}
              onPress={() => setCamera(null)}
              style={{ backgroundColor: colors.glassStrong, borderWidth: 0 }}
            />
          </SafeAreaView>
        </View>
      ) : (
        <SafeAreaView style={[shared.screen, shared.content]}>
          <Card style={{ alignItems: 'center', gap: 6 }}>
            {result ? (
              <Image source={{ uri: result.photo }} style={styles.photo} resizeMode="contain" />
            ) : (
              <Thumbnail name={p.name} pk={pk} has={!!p.hasFace} session={session} />
            )}
            <Text
              style={{ fontSize: 18, fontWeight: '800', color: colors.text, textAlign: 'center' }}
            >
              {p.name}
            </Text>
            <Text style={shared.sub}>
              Crachá {p.badge}
              {p.role ? ' · ' + p.role : ''}
            </Text>
            {result ? (
              <Text style={shared.sub}>
                {result.samples.length} vetores do rosto
                {result.samples.length < 6
                  ? ' (poucos: tente de novo com mais luz, seguindo as poses)'
                  : ''}
              </Text>
            ) : (
              <Text style={shared.sub}>
                {p.hasDescriptor && p.hasFace
                  ? 'Foto e rosto cadastrados — vale para o reconhecimento'
                  : p.hasDescriptor
                    ? 'Rosto cadastrado, mas sem foto guardada — tire uma foto para completar'
                    : p.hasFace
                      ? 'Foto sem rosto reconhecível — tire outra'
                      : 'Sem rosto cadastrado'}
              </Text>
            )}
          </Card>
          <Notice text={msg} />
          {similar ? (
            <Card style={{ gap: 8 }}>
              <Text style={{ fontWeight: '700', color: colors.redText }}>
                Rosto parecido com outra pessoa
              </Text>
              <Text style={{ color: colors.text }}>{similar}</Text>
              <Button
                title="Não salvar"
                type={ButtonType.Outline}
                onPress={() => {
                  setSimilar(null);
                  setResult(null);
                }}
              />
              <Button
                title="São pessoas diferentes (gêmeos): salvar"
                type={ButtonType.Danger}
                onPress={() => {
                  setSimilar(null);
                  save(true);
                }}
              />
            </Card>
          ) : result ? (
            <>
              <Button title="Salvar foto" onPress={() => save(false)} busy={busy} />
              <Button
                title="Tirar outra"
                type={ButtonType.Outline}
                onPress={() => openCamera('user')}
              />
            </>
          ) : (
            <>
              <Button
                title={
                  p.hasFace
                    ? 'Tirar nova foto (câmera da frente)'
                    : 'Cadastrar foto (câmera da frente)'
                }
                onPress={() => openCamera('user')}
              />
              <Button
                title="Usar a câmera de trás"
                type={ButtonType.Outline}
                onPress={() => openCamera('environment')}
              />
              {p.hasFace ? (
                <Button
                  title="Remover foto"
                  type={ButtonType.Danger}
                  onPress={remove}
                  busy={busy}
                />
              ) : null}
            </>
          )}
          <Button
            title="Voltar para a lista"
            type={ButtonType.Outline}
            onPress={() => onClose(false)}
          />
        </SafeAreaView>
      )}
    </Modal>
  );
}
