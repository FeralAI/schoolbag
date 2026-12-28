"""Writes mod/schoolbag/resources/gfx/ui/schoolbag_white_half.anm2: the eternal
heart's white half alone, laid over one side of a heart.

It points at the game's own gfx/ui/ui_hearts.png, loaded from the player's copy
of the game, so the mod ships no art. The picture is the left half (8 x 16, from
XCrop 48) of the game's WhiteHeartHalf, drawn with no FlipX and no clipping:
  "Right"  over the heart's right half, mirrored here (XScale -100)
  "Left"   over the left half of a heart drawn flipped (Esau's)
A heart's picture (pivot 8, 8) has its middle half a pixel left of the point it
is rendered at, and a flipped one half a pixel right, so each side is moved a
pixel to meet it.
"""
import os
OUT = os.path.join(os.path.dirname(__file__), '..', 'mod', 'schoolbag', 'resources', 'gfx', 'ui')

ROOT = ('<RootAnimation><Frame XPosition="0" YPosition="0" XScale="100" YScale="100" Delay="1" Visible="true" '
        'RedTint="255" GreenTint="255" BlueTint="255" AlphaTint="255" RedOffset="0" GreenOffset="0" '
        'BlueOffset="0" Rotation="0" Interpolated="false"/></RootAnimation>')


def animation(name, x, xscale):
    frame = ('<Frame XPosition="%d" YPosition="0" XPivot="8" YPivot="8" XCrop="48" YCrop="0" Width="8" Height="16" '
             'XScale="%d" YScale="100" Delay="1" Visible="true" RedTint="255" GreenTint="255" BlueTint="255" '
             'AlphaTint="255" RedOffset="0" GreenOffset="0" BlueOffset="0" Rotation="0" Interpolated="false"/>'
             % (x, xscale))
    return ('<Animation Name="%s" FrameNum="1" Loop="false">%s<LayerAnimations>'
            '<LayerAnimation LayerId="0" Visible="true">%s</LayerAnimation></LayerAnimations>'
            '<NullAnimations/><Triggers/></Animation>' % (name, ROOT, frame))


anims = [animation('Right', -1, -100), animation('Left', 1, 100)]
xml = ('<AnimatedActor>\n'
       '<Info CreatedBy="Schoolbag" CreatedOn="28.12.2026 00:00:00" Version="1" Fps="30"/>\n'
       '<Content><Spritesheets><Spritesheet Path="ui_hearts.png" Id="0"/></Spritesheets>'
       '<Layers><Layer Name="Main" Id="0" SpritesheetId="0"/></Layers>'
       '<Nulls/><Events/></Content>\n'
       '<Animations DefaultAnimation="Right">\n%s\n</Animations>\n</AnimatedActor>\n' % '\n'.join(anims))
os.makedirs(OUT, exist_ok=True)
path = os.path.join(OUT, 'schoolbag_white_half.anm2')
open(path, 'w').write(xml)
print(path, len(xml))
