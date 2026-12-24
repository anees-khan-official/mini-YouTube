const SIDE = 512

/**
 * Cuts the middle square out of a picture and makes it small before it is sent. The browser
 * also turns phone photos the right way up.
 */
export async function squarePhoto(file) {
  const bitmap = await createImageBitmap(file)
  const side = Math.min(bitmap.width, bitmap.height)
  const canvas = document.createElement('canvas')
  canvas.width = canvas.height = Math.min(side, SIDE)
  const context = canvas.getContext('2d')
  context.fillStyle = '#fff' // behind transparent pictures
  context.fillRect(0, 0, canvas.width, canvas.height)
  context.drawImage(bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side, 0, 0, canvas.width, canvas.height)
  bitmap.close()
  return new Promise((resolve, reject) => canvas.toBlob(
    (blob) => (blob ? resolve(blob) : reject(new Error('Could not read the picture'))),
    'image/jpeg',
    0.9,
  ))
}
