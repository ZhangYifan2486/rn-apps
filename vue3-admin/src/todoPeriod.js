export function todoRange(type, today) {
  const year = today.getFullYear()
  const month = today.getMonth()
  const monday = today.getDate() - (today.getDay() + 6) % 7
  const days = type === 'WEEKLY'
    ? [new Date(year, month, monday), new Date(year, month, monday + 6)]
    : [new Date(year, month, 1), new Date(year, month + 1, 0)]
  const pad = (n) => String(n).padStart(2, '0')
  return days.map(d => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`)
}
