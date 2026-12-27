---
status: done
---
# Touch Editor Stacks Buttons Left Alone

## Description
Bug seen by the Product Owner on 2026-12-27: after adding quick save, quick load and menu buttons in the touch editor, L1 and R1 are hidden exactly under L2 and R2, over the D-pad and the right stick. The editor pushes the controls under its toolbar just below it, and stores these temporary places as soon as anything else is changed.

## Acceptance Criteria
- [x] After adding or moving a button, the controls the player left alone keep the place they had before the editor was opened.
- [x] On PlayStation, Nintendo 64 and GameCube in portrait, no two shoulder buttons are stored at the same place.
- [x] Reset still brings back the default layout, and a control the player did move stays where they put it.

## Notes
- Cause: `TouchEditor.layoutChange` stores `layout`, which `withPanel` pushed with `clearOf`. `TouchEditorTest` has a test that expects it: "dragging another control after the opening push stores the pushed layout".
- Reproduced by computing with a 411 x 923 dp screen and a 442 dp toolbar: L and L2 both stored at y 464, as on the Product Owner's screenshot. PSP and Super Nintendo shoulders are moved too, not stacked.
- Layouts already stored this way are not repaired.
- The Product Owner chose a panel that folds (2026-12-27) to reach the buttons it covers (ADR 061).
