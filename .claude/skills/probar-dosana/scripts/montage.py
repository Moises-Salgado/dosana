import sys
from PIL import Image
out, files = sys.argv[1], sys.argv[2:]
ims = [Image.open(f).convert('RGB') for f in files]
h = 1400
ims = [im.resize((int(im.width * h / im.height), h)) for im in ims]
W = sum(im.width for im in ims) + 12 * (len(ims) - 1)
sheet = Image.new('RGB', (W, h), (255, 0, 255))
x = 0
for im in ims:
    sheet.paste(im, (x, 0)); x += im.width + 12
sheet.save(out)
print(out, sheet.size)
