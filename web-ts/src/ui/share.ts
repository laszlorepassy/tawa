// The system's share sheet, where the browser has one.

export const canShareText = (): boolean => typeof navigator.share === 'function';

const asFile = (name: string, content: string, type: string): File => new File([content], name, { type });

const takes = (file: File): boolean => typeof navigator.canShare === 'function' && navigator.canShare({ files: [file] });

export const canShareFiles = (): boolean => takes(asFile('a.txt', '', 'text/plain'));

/** `false` when it could not be shared; a sheet closed without choosing is not a failure. */
export const share = async (data: ShareData): Promise<boolean> => {
  try {
    await navigator.share(data);
  } catch (failure) {
    return failure instanceof DOMException && failure.name === 'AbortError';
  }
  return true;
};

/** A browser that does not take the file's own type gets it as plain text. */
export const shareFile = (name: string, content: string, type: string): Promise<boolean> => {
  const own = asFile(name, content, type);
  return share({ files: [takes(own) ? own : asFile(`${name}.txt`, content, 'text/plain')] });
};
