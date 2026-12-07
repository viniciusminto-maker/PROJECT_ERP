/*
 * Seções do cadastro que gravam na hora (cadastro já salvo), como no painel atual:
 *  - Cerca virtual (src/js/cerca.js): várias cercas por colaborador (centro + raio), toque no mapa marca o centro;
 *  - Mensagens para o app (src/js/mensagens.js): aparecem no app antes da confirmação do ponto;
 *  - Aulas do professor (src/js/aulas.js): horas-aula escolhidas viram a agenda de aulas usada no cálculo do professor.
 */
export { VirtualFence } from "./VirtualFence";
export { AppMessages } from "./AppMessages";
export { TeacherLessons } from "./TeacherLessons";
import "../../assets/styles/locations.css";
