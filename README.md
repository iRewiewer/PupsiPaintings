# PupsiPaintings

PupsiPaintings lets you turn your own images into Minecraft paintings. Import and crop a photo or screenshot, edit it in-game, then display it with a 3D frame and plaque or set it on an easel.

**PupsiPaintings 1.20** targets **Minecraft 1.20.1**, **Forge 47.4.20**, and **Java 17**. For multiplayer, install the same mod version on the server and each client.

## In Minecraft

1. Press **P** to open PupsiPaintings, or right-click while holding a **Paint Set**. You can change the shortcut under **Options → Controls → Key Binds → PupsiPaintings**.
2. Select **Import file** and choose a PNG, JPEG, BMP or GIF. For a GIF, the painting uses the first frame.
3. New paintings start at 4 blocks wide by 3 blocks high. Adjust either dimension from 1 to 16 blocks. The editor uses 16 image pixels along each block edge. The crop follows the proportions of the chosen block dimensions.
4. Open **Crop** and drag the selection to position it. Scroll over the left source image or use **−** and **+** to adjust what the painting includes. Scroll over the right preview to magnify it, right-drag to pan, and click **Fit** to see the whole crop again. Nearest-neighbor resizing is the default. Increase smoothing to blend toward Lanczos2.
5. In **Crayon**, use the palette or eyedropper to select a color. Both add the selection to recent colors immediately. The palette offers spectrum, HEX and opacity controls. Enter `#RRGGBB` for an opaque color or `#RRGGBBAA` with alpha at the end. Drag with **Brush** to draw freehand or with **Line** to preview a straight line. Hold **Ctrl** to snap the line to 15-degree angles and release the mouse to commit. Scroll or use **−** and **+** to magnify the canvas, right-drag to pan, and use **Fit** to see the whole canvas. **Ctrl+Z** undoes a stroke or line and **Ctrl+Y** redoes it inside the editor.
6. New paintings start in **Normal** mode with room lighting. Use the toggle at the top to switch to **Glow**. Open **Decorations** to choose a frame or add a plaque. Use the controls on the right to try **Thin**, **Standard**, or **Wide** trim and **Outside picture** while the combined preview updates on the left. Choose **No frame** in the style selector for an unframed canvas. Enter a title and select **Paint**. Your Minecraft player name supplies the artist credit. Your inventory receives a `minecraft:painting` item whose tooltip shows the artwork, title, author and dimensions. Place it on a wall with enough space and backing blocks. Use Creative pick-block on the placed artwork to obtain another copy.

In Survival, creating a painting uses one Paint Set from your inventory. Craft it with one paper, one stick and one feather. In Creative, you can paint directly from the shortcut or find the **Paint Set** under **Tools & Utilities**. The item ID is `pupsipaintings:paint_set`.

The editor previews the same pixels it saves. The smoothing slider affects how the imported image is resized to fit the chosen blocks. The editor magnifies those output pixels with nearest-neighbor filtering.

## Layers, tools, and projects

- The layer list runs from top to bottom. Select a layer to edit it, use the arrows to reorder it, toggle visibility to hide or show it, and use **Merge down** to combine it with the next visible layer below. The preview updates as the stack changes. Layer edits and changes to the stack support Undo and Redo.
- **Eraser** clears pixels on the active layer to transparency, revealing the layers below. **Fill** recolors connected pixels on the active layer. **Wand** selects connected matching pixels from the visible artwork. For Fill and Wand, use **Tolerance** in the tool menu to include similar colors. **Rectangle** and **Lasso** select by shape. A selection limits edits to the selected pixels. Use **Delete** to clear the selected pixels or **Escape** to clear the selection.
- **Burn** darkens pixels, **Dodge** lightens them, and **Smudge** drags color from one pixel into the next. Adjust **Strength** in the tool menu. Use **Rotate** to preview an angle and apply it to the active layer or selection. The canvas keeps its dimensions. Pixels rotated beyond the canvas edge are clipped, and Undo restores them.
- Use **Project → Save project** or **Open project** for editable `.pupsipainting` files. Projects store layers, visibility, the source image, crop, title, frame, plaque, panel layout and lighting mode. Reopened projects start a new undo history. **Paint** creates a painting from the combined visible layers.

Use **Zoom step** in the settings cog to control the amount of zoom from one mouse-wheel notch or one press of **+** or **−** where available. The step defaults to 5% across the editor. Select 5% through 50% in steps of 5 percentage points. Zooming out reverses the increment. Changing the setting keeps the current magnification.

Open the settings cog and enable **Remember recently used colours** to keep the eight most recent colors across Minecraft restarts. With the checkbox off, the toolbar keeps those colors for the current client session. The checkbox defaults to off and is saved in `config/pupsipaintings-client.json`.

In the settings cog, **Canvas brightness** sets how bright the front of a Glow painting looks. **Emitted light level** controls how much it lights nearby blocks. Both sliders range from 0 to 15. Canvas brightness defaults to 15 and emitted light defaults to 14. New Glow paintings store these settings when you select **Paint**.

Right-click a placed PupsiPaintings painting while holding a **Paint Set** to edit its lighting, position or decorations. The editor opens with the painting’s current settings. Select **Apply** to update the painting in place. An outside frame overhangs the painting's wall footprint as decoration. Editing leaves the artwork on the wall and keeps the Paint Set in your hand.

Right-click into empty space while holding a **PupsiPaintings painting** to edit it in the full editor. The saved artwork opens as an editable image layer with a new transparent paint layer above it. Use **Apply** to update every copy in the held stack. Copies held elsewhere and paintings already on a wall keep their own artwork. Use a `.pupsipainting` project to resume work with the original layers.

## Painting Album

Find the **Painting Album** under **Tools & Utilities** in Creative, or craft one with a book and a paper. In the inventory, pick up a PupsiPaintings painting on the cursor and right-click the Album to move one painting into it. In Creative, use the **Survival Inventory** tab for this. Each Album holds up to 32 paintings.

Hold the Album and right-click to open it. Turn the pages to preview each painting. **Take out** moves the selected original to your inventory with its frame, Glow settings and other item data. The album keeps the painting if your inventory is full.

Select **Grid** to see thumbnails of the whole Album. Drag a thumbnail onto the spot you want. The paintings between those spots shift over and the Album saves the order. Click a thumbnail to open its full preview.

## Easels, split panels, and plaques

- Find an **Easel** under **Tools & Utilities** or craft one with six sticks. Place it on a solid floor. Right-click it with a PupsiPaintings painting to mount the original, and right-click with an empty hand to take it back. Shift-right-click the easel to preview its tilt from 0° to 30° back from vertical. The canvas and upper supports move together as you adjust the slider. Select **Apply** to save. If something blocks the new angle, adjust the draft and try again. The artwork keeps its aspect ratio, frame and Glow canvas brightness. Large canvases are scaled to fit the stand.
- In the painting editor, use **Panels** to split the artwork into two or three paintings across or down. The preview shows the cuts. Leave room in your inventory for all the pieces, then place the paintings in numbered order. A set uses one Paint Set in Survival.
- Open **Position** from a placed painting’s settings to preview each pixel nudge on the wall. Each axis allows −16 to +16 pixels from the placement position, and split panels can move independently. Use the buttons or arrow keys, then **Back → Apply** to save. The destination needs clear space and wall backing. Discarding the draft restores the saved position on screen.
- Open **Decorations** in the painting editor or on a placed painting to select its frame, choose one of ten plaque styles, and write a description. Scroll over the left preview to zoom and right-drag to pan. When painting a diptych or triptych, choose which numbered panel gets the plaque to preview that panel. The plaque attaches at the bottom center of the frame or canvas. Use **Text position** to place its reading card **Above**, **Below**, **Left**, **Right**, or **Center**. Left and right are relative to someone facing the painting. Center places the card directly over the plaque. Look directly at the plaque to see the title in yellow italics followed by the artist, with the description in light gray. Right-click the plaque to pin the card in place while you look around. Right-click it again or move more than 50 blocks away to close it. Right-clicking another plaque pins that card instead.

## Build and run

Install JDK 17 and set `JAVA_HOME` to its directory. The checked-in Gradle wrapper downloads the build dependencies on the first run.

- Windows build: `gradlew.bat build` from this directory.
- Linux or macOS build: `sh ./gradlew build` from this directory.
- Development client: `run.bat` or `sh ./run.sh`. This starts a separate Forge client with its game directory under `run/`.
- To install a local build, copy `build/libs/pupsipaintings-forge-1.20.1-1.20.jar` to the profile’s `mods` directory while Minecraft is closed. Remove any older PupsiPaintings JAR from that directory.

## World data

The item stores an image identifier, wall dimensions, title, author and optional Glow settings. The placed `pupsipaintings:custom_painting` entity saves the same information. Images are stored under the world’s `data/` directory, so backing up the complete world preserves them. Existing items and placed paintings can still share an image after it has been broken or copied. Keep the mod installed in worlds where you have used it. Moving a painting item into another world also requires its corresponding image data.

Paintings saved before Glow start in Normal mode and retain their original sizes and artwork, including borders already saved into the image. Their lighting can be edited in place. Room light uses invisible, replaceable blocks in unoccupied spaces covered by a glowing painting. Each dimension saves the source locations so the mod can restore the original air when a painting comes down or stops emitting light, including when part of the frame crosses an unloaded chunk.

Older Glow paintings and client settings preserve their canvas brightness and actual room light when loaded. If the previous **Emits light** checkbox was off, the emitted light level opens at 0.

Frame selections, width and the outside option are stored on painting items, placed paintings and editable project files. Existing paintings without a width setting use **Standard**. Breaking or picking a framed painting preserves its frame. Projects using Thin or Wide use file format v5. Projects using Standard retain their earlier framing format.

The Album (`pupsipaintings:painting_album`) stores the original item stacks on the Album itself. Its artwork references the same world data as loose paintings, so cross-world previews need the corresponding images in the destination world.

An easel stores its tilt and mounted painting with the stand. Each split panel is a separate painting with its own image data. Wall offsets and attached plaques are saved on the entity and on its picked or dropped painting item. Older saved plaques default to **Above**. Projects with a different text position use file format v6. Older paintings without plaque data load with no plaque. Existing plaque block registrations support legacy world data and supply the ten attached style models. Forge ignores the retired standalone item mapping when loading older registry snapshots.

Applying changed pixels to a held painting assigns a new image identifier to that stack. Changes to the title, lighting or decorations reuse the saved image when the pixels match. The held edit starts with Forge's item-use event, while wall placement uses the separate block interaction. [Forge item-use event documentation](https://lexxie.dev/forge/1.20.1/net/minecraftforge/event/entity/player/PlayerInteractEvent.RightClickItem.html)

## License

PupsiPaintings is licensed under the [GNU Affero General Public License, version 3](LICENSE).
