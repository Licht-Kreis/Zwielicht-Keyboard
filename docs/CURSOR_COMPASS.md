# Cursor compass

Enable the precision pointing stick and **Cursor compass** together. The compass is off by default.
Hold the stick to replace the suggestion bar with a bearing tape. Pull farther to expand the speed rail.
The diamond shows the direction of the pull. The cursor can still move straight when a slight diagonal
drift would make precision editing harder.

## Selecting text

With the stick held, place a second finger on the keyboard. The diamond becomes hollow and end caps
appear on the rail. Lift the second finger to return to movement. The compact bar prioritises selection
status over the bearing.

The number beside **SEL** uses the editor's selection offsets in UTF-16 units. A single emoji can take
multiple units. The display caps at 9999+. If the editor does not report a range, or the field is private
or a password, only **SEL** appears. The compass does not request selected text to calculate the count.

## Appearance and accessibility

The compass follows the keyboard theme and the pointing stick's colour setting. It adjusts colours for
legibility and uses an opaque surface over wallpaper. High contrast uses black and white and leaves the
keys undimmed. Larger system fonts increase the main bearing by up to 15% to fit the available height.

With TalkBack, focus **Precision pointing stick** and open the actions menu. Choose a direction to move
the cursor or extend the selection. In single-line editors, up and down use Home and End. The editor
decides how it handles these commands. Actions are available when the stick is present and the compass
is enabled. Horizontal and vertical movement totals are relative to the current hold.

## Device checks

- Check Metro and Fluent in both light and dark modes with the stick on both sides. Change the accent and custom stick colour.
- Test high contrast, large text and disabled animations. Release the stick during a fast direction change.
- Select forward and backward, then lift either finger first. Verify that the modifier never types a key.
- Test the eight accessibility actions with TalkBack in single-line and multiline editors.
- Hold at centre, move, return to centre and move again. Check for unexpected motion or haptics.
- Fold and unfold during a hold, then switch editors. Check that the suggestion bar returns.
