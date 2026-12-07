/*
 * Face registration of the employees by the PEOPLE MANAGER (PE-13). Only someone marked as "Gestor de pessoas" in the
 * registration (panel › Pessoas › Trabalho) gets in, by their OWN face: the gate reads the face, the server checks it
 * (employee credential) and returns a 7-day grant for this device. No site password.
 * Lists the active employees (all / with photo / without photo), registers with the poses (up to 12 vectors, same
 * algorithm as app 2.x) and removes. Without internet: the grant this manager already got on this device is used; the
 * photos go to the queue and already work here.
 */
import { FlatList, Pressable, Text, TextInput, View } from 'react-native';
import { Notice, Card, colors, shared } from '@/components/base';
import { Gate, GateMode } from '@/components/Gate';
import { useHrPeople } from '@/hooks/useHrPeople';
import { filterPeople, PhotoFilter, type HrPerson } from '@/utils/hr';
import { PersonEnrollment } from '@/components/hr/PersonEnrollment';
import { PersonRow } from '@/components/hr/PersonRow';
import { THUMBNAILS } from '@/components/hr/Thumbnail';
import { styles } from '@/components/hr/styles';

function PeopleManager() {
  const {
    app,
    session,
    refusal,
    q,
    setQ,
    filter,
    setFilter,
    all,
    pending,
    msg,
    person,
    setPerson,
    load,
  } = useHrPeople();

  if (!session)
    return (
      <View style={[shared.screen, shared.content]}>
        <Card style={{ gap: 8 }}>
          <Text style={{ fontSize: 17, fontWeight: '800', color: colors.text }}>
            Editar fotos dos colaboradores
          </Text>
          <Text style={shared.sub}>
            Só quem está marcado como “Gestor de pessoas” no cadastro (painel › Pessoas › Trabalho)
            altera as fotos, entrando pelo próprio rosto.
          </Text>
          <Notice text={refusal || 'Conferindo se você é gestor de pessoas…'} />
        </Card>
      </View>
    );

  // "Com foto" = photo stored in the registration (or in this device's queue), not only the recognition face
  const hasPhoto = (x: HrPerson) => !!x.hasFace || pending.has(x.id);
  const list = filterPeople(all, q, filter, hasPhoto);

  return (
    <View style={shared.screen}>
      <View style={[shared.content, { paddingBottom: 0 }]}>
        <Text style={shared.sub}>
          Gestor de pessoas: {session.manager}
          {session.online ? '' : ' · SEM INTERNET (as fotos vão para a fila)'}
        </Text>
        <TextInput
          style={shared.field}
          placeholder="Nome ou crachá"
          value={q}
          onChangeText={setQ}
          autoCorrect={false}
        />
        <View style={{ flexDirection: 'row', gap: 8 }}>
          {[PhotoFilter.All, PhotoFilter.WithPhoto, PhotoFilter.WithoutPhoto].map((option) => (
            <Pressable
              key={option}
              onPress={() => setFilter(option)}
              style={[styles.chip, filter === option && styles.chipOn]}
            >
              <Text style={[styles.chipText, filter === option && shared.chipTextOn]}>
                {option === PhotoFilter.All
                  ? 'Todos'
                  : option === PhotoFilter.WithPhoto
                    ? 'Com foto'
                    : 'Sem foto'}
              </Text>
            </Pressable>
          ))}
        </View>
        <Notice text={msg} />
      </View>
      <FlatList
        data={list}
        keyExtractor={(p) => p.id}
        contentContainerStyle={{ padding: 16, gap: 8 }}
        renderItem={({ item: p }) => (
          <PersonRow
            p={p}
            session={session}
            queued={pending.has(p.id)}
            onPress={() => setPerson(p)}
          />
        )}
        ListEmptyComponent={
          <Text style={shared.empty}>{q ? 'Ninguém encontrado.' : 'Ninguém neste filtro.'}</Text>
        }
      />
      {person ? (
        <PersonEnrollment
          person={person}
          session={session}
          onClose={(changed) => {
            setPerson(null);
            if (changed) {
              THUMBNAILS.delete(person.id);
              load();
              app.reloadFaces();
              if (session.online) app.sync(true);
            }
          }}
        />
      ) : null}
    </View>
  );
}

export default function HrFaceEnrollmentScreen() {
  return (
    <Gate mode={GateMode.People}>
      <PeopleManager />
    </Gate>
  );
}
