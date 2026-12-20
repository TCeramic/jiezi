B="D:/Blender/blender-5.3.0-windows-x64/blender.exe"
"$B" -b jiezi.blend -P preview.py -- open open 4.2,-3.6,2.3,0,0,0.75,35 2>&1 | grep -iE "error|Traceback"
"$B" -b jiezi.blend -P preview.py -- closed closed 4.2,-3.6,1.8,0,0,1.0,35 2>&1 | grep -iE "error|Traceback" 
"$B" -b jiezi.blend -P preview.py -- seed close 2.6,-2.3,1.75,0.2,-.3,0.45,40 2>&1 | grep -iE "error|Traceback"
python -c "
from PIL import Image
a=[Image.open(f'prev/{n}.png').convert('RGB') for n in ('open','closed','close')]; im=Image.new('RGB',(1920,1200)); im.paste(a[0],(0,0)); im.paste(a[1],(960,0)); im.paste(a[2].resize((960,600)),(0,600)); t=Image.open('tex/seat_albedo.png').convert('RGB').resize((600,600)); im.paste(t,(980,600)); im.save('prev/sheet.png')"
