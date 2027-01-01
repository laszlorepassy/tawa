// The name of a weekday standing by itself. Hungarian writes it with a small letter, and the browser gives some of the
// short forms with a capital ("P"); English and the other languages keep what the browser says.

export const weekdayName = (date: Date, lang: string, options: Intl.DateTimeFormatOptions): string => {
  const name = new Intl.DateTimeFormat(lang, options).format(date);
  return lang === 'hu' ? name.toLocaleLowerCase('hu') : name;
};
