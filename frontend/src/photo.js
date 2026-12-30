/** 그림으로 읽기. SVG는 createImageBitmap이 읽지 못해 <img>로 (안의 스크립트는 실행되지 않음) */
async function read(file) {
  if (file.type !== 'image/svg+xml') return createImageBitmap(file, { imageOrientation: 'from-image' })
  const url = URL.createObjectURL(file)
  try {
    const img = new Image()
    img.src = url
    await img.decode()
    return img
  } finally {
    URL.revokeObjectURL(url)
  }
}

/** 사진 파일 → 회전을 맞춘 JPEG Blob (정한 폭·높이 이하, 투명한 배경은 흰색) */
export async function shrink(file, maxWidth, maxHeight) {
  const bmp = await read(file)
  const fit = Math.min(maxWidth / bmp.width, maxHeight / bmp.height)
  const scale = file.type === 'image/svg+xml' ? fit : Math.min(1, fit) // SVG는 키워도 흐려지지 않음
  const canvas = document.createElement('canvas')
  canvas.width = Math.round(bmp.width * scale)
  canvas.height = Math.round(bmp.height * scale)
  const g = canvas.getContext('2d')
  g.fillStyle = '#fff'
  g.fillRect(0, 0, canvas.width, canvas.height)
  g.drawImage(bmp, 0, 0, canvas.width, canvas.height)
  bmp.close?.()
  return new Promise((ok, fail) => canvas.toBlob((b) => (b ? ok(b) : fail(new Error('사진을 읽지 못했습니다.'))), 'image/jpeg', 0.9))
}
