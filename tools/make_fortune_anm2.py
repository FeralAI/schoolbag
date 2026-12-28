"""Writes mod/schoolbag/resources/gfx/ui/schoolbag_fortune.anm2.

An animation file of our own that points at the game's fortune paper
(gfx/ui/effect_024.2_fortunepaper.png, loaded from the player's copy of the
game), so the mod can draw it less see-through than the game does without
shipping any art. It is the game's ui_fortunepaper.anm2 (the same three
animations, frames, crops, pivots and in-between frames) with one difference:
the whole paper is drawn at TINT of 255, where the game's own is 200.
"""
import os

OUT = os.path.join(os.path.dirname(__file__), '..', 'mod', 'schoolbag', 'resources', 'gfx', 'ui', 'schoolbag_fortune.anm2')
TINT = 230
PIVOT_X, PIVOT_Y = 144, 30
# name, length, the sheet's crop (y, width, height), whether the last key is in-between, the SlideOut frame
PAPERS = (('Text', 60, (0, 416, 64), True, 55),
          ('Text2', 81, (64, 304, 80), False, 76),
          ('Text3', 105, (144, 304, 112), False, 100))


def keys(length, last):
    """The paper's keyframes: x, x and y scale, how long, in-between."""
    return ((-800, 300, 20, 1, True), (-639, 260, 36, 1, False), (-450, 220, 52, 1, False),
            (-250, 180, 68, 1, False), (-70, 140, 84, 1, False), (10, 95, 105, 3, True),
            (0, 100, 100, length - 18, False), (0, 100, 100, 4, True), (-20, 95, 110, 5, True),
            (800, 300, 20, 1, last))


def frame(x, sx, sy, delay, between, extra='', alpha=255):
    return ('<Frame XPosition="%d" YPosition="0" %sXScale="%d" YScale="%d" Delay="%d" Visible="true" '
            'RedTint="255" GreenTint="255" BlueTint="255" AlphaTint="%d" RedOffset="0" GreenOffset="0" '
            'BlueOffset="0" Rotation="0" Interpolated="%s"/>'
            % (x, extra, sx, sy, delay, alpha, 'true' if between else 'false'))


def animation(name, length, crop, last, out):
    y, w, h = crop
    cut = 'XPivot="%d" YPivot="%d" XCrop="0" YCrop="%d" Width="%d" Height="%d" ' % (PIVOT_X, PIVOT_Y, y, w, h)
    layer = ''.join(frame(*k, extra=cut) for k in keys(length, last))
    centre = ''.join(frame(*k) for k in keys(length, last))
    return ('<Animation Name="%s" FrameNum="%d" Loop="false">'
            '<RootAnimation>%s</RootAnimation>'
            '<LayerAnimations><LayerAnimation LayerId="0" Visible="true">%s</LayerAnimation></LayerAnimations>'
            '<NullAnimations><NullAnimation NullId="0" Visible="true">%s</NullAnimation></NullAnimations>'
            '<Triggers><Trigger EventId="0" AtFrame="2"/><Trigger EventId="1" AtFrame="%d"/></Triggers>'
            '</Animation>' % (name, length, frame(0, 100, 100, length, False, alpha=TINT), layer, centre, out))


xml = ('<AnimatedActor>\n'
       '<Info CreatedBy="Schoolbag" CreatedOn="27.12.2026 00:00:00" Version="1" Fps="30"/>\n'
       '<Content><Spritesheets><Spritesheet Path="Effect_024.2_FortunePaper.png" Id="0"/></Spritesheets>'
       '<Layers><Layer Name="Main" Id="0" SpritesheetId="0"/></Layers>'
       '<Nulls><Null Name="Center" Id="0"/></Nulls>'
       '<Events><Event Name="SlideIn" Id="0"/><Event Name="SlideOut" Id="1"/></Events></Content>\n'
       '<Animations DefaultAnimation="Text">\n'
       + ''.join(animation(*p) + '\n' for p in PAPERS)
       + '</Animations>\n</AnimatedActor>\n')
os.makedirs(os.path.dirname(OUT), exist_ok=True)
open(OUT, 'w').write(xml)
print(OUT, len(xml))
