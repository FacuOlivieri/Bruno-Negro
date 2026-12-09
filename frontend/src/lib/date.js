// 'yyyy-MM-dd' (LocalDate del backend) a 'dd/mm/aaaa'. Se parte el texto a mano: new Date('2026-01-05') es UTC
// y en Argentina mostraría el día anterior.
export function formatDate(text) {
  const [year, month, day] = String(text ?? '').split('-');
  return year && month && day ? `${day}/${month}/${year}` : '';
}
