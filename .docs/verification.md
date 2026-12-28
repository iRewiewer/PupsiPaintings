# Verification history

Version 1.1.0 built against Forge 47.4.20. An isolated Forge client rendered a 128×64 checkerboard with sharp pixel edges and exercised portrait cropping, smoothing, crayon strokes, Undo, and draft confirmation. Four isolated Forge GameTests passed for placement, wall rejection and vanilla painting compatibility, image persistence, and Paint Set consumption.

Version 1.2.0 moves the native file chooser off the client thread so Minecraft can keep responding while it is open. Headless checks covered 1920×1080 PNG and JPEG import, color and alpha conversion, translucent stroke overlap, and Undo. The color selector and native chooser are ready for a live client test.

Version 1.3.0 built against Forge 47.4.20. A standalone check verified full-length Unicode title and image bytes round-trip through the upload codec. Inventory hover and the updated editor are ready for a live client test.

Version 1.4.0 built against Forge 47.4.20. Headless checks covered restoring recent colors across JVM restarts, toggling persistence, and undo and redo across canvas resizing and framing adjustments.

Version 1.5.0 built against Forge 47.4.20. Headless checks covered cursor-anchored canvas zoom, panning and fit bounds, and immediate color selection from HEX or a completed palette gesture.

Version 1.5.1 built against Forge 47.4.20. The packaged editor was checked for separate wheel handlers for the source crop and the preview camera.

Version 1.6.0 built against Forge 47.4.20. Three isolated Forge GameTests verified propagated room light, removal and air restoration, preservation of existing light blocks, non-emitting modes, and overlapping sources. Headless checks covered all 16 renderer brightness levels and persistence of Glow defaults.

Version 1.7.0 adds right-click lighting edits. Six isolated Forge GameTests covered in-place light changes, repair of affected air and overlapping sources, saved and picked painting metadata, and the requirement to hold a Paint Set within reach of the painting.

Version 1.8.0 separates canvas brightness and emitted block light. Seven isolated Forge GameTests covered both levels behaving independently, application timing, and save and pick-block behavior. Headless checks covered legacy artwork and client settings, and round-tripping both levels through the edit and upload packets.

Version 1.8.1 makes the emitted level the only emission control. The Forge build and headless checks passed for older paintings, client settings, and emission data sent over the network.

Version 1.9.0 adds configurable zoom steps. The Forge build and headless checks passed for settings persistence, default and custom step sizes, fractional scrolling, cursor anchoring, and the 1× and 8× zoom limits.

Version 1.10.0 adds the Line tool and saved 3D frames. Headless checks covered snapping, transparent lines, Undo/Redo, frame geometry and the upload and edit packets. A disposable Forge GameTest checked placement, frame changes, saved entities and Creative pick-block.

Version 1.11.0 adds the layer stack, editing tools and local project files. The Forge build and headless checks passed for toolbar layout and gestures, compositing, source-layer erasures, resize and crop, selection-aware tools, arbitrary rotation, Undo/Redo, and project and PNG round trips. The placed-painting renderer, network upload and world data formats are unchanged from 1.10.0.

Version 1.12.0 adds held-stack editing. Three isolated Forge GameTests passed for keeping linked copies intact, preserving metadata and count, and rejecting stale edits. Headless checks covered packet sizes, legacy canvas dimensions and the held painting's lighting controls.

Version 1.13.0 adds the Glow and 4×3 import defaults and outside frame placement. Headless checks covered import defaults, frame preview geometry, checkbox interactions and old and new project files. A disposable Forge GameTest checked placement, held and placed edits, save and reload, and Creative pick-block.

Version 1.14.0 adds five frame styles. Headless checks covered inside and outside geometry, fit in the frame browser, carousel navigation, and frame data in project files and network packets.

Version 1.15.0 adds the Painting Album. Five disposable Forge GameTests checked inventory clicks, metadata after saving and reloading, stale requests, full inventories in Survival and Creative, held Album preview access, and the 32-painting limit. Headless browser checks covered layout, page navigation, and dismissal.

Version 1.16.0 adds easels, split panels, wall offsets, and museum plaques. Ten disposable Forge GameTests checked easel placement and tilt, exact painting recovery, panel pixel slicing and delivery, wall shifts and backing, and plaque placement and persistence. Headless checks covered the editor controls, packet formats, and saved light footprints crossing chunk boundaries. All 40 plaque style and direction variants resolve their models and textures. In-game visual review is pending.

Version 1.17.0 adds the in-world position preview and shared Decorations page. Four disposable Forge GameTests covered attached plaque placement and saves, selection of an individual split panel, and held-stack changes. Headless checks covered all wall directions, plaque geometry and sightlines, UI drafts, packet formats, and old and decorated project files. In-game visual review is pending.

Version 1.18.0 adds tiled frame and easel textures, easel support clearance, and three frame widths. Six disposable Forge GameTests covered easel placement and recovery, frame widths on wall paintings, held editing and split output. Headless checks covered texture density, easel clearance across tilts and canvas sizes, layout and frame controls, and project formats v1 through v5. In-game visual review is pending.

Version 1.18.1 adds the live easel tilt preview. Headless checks covered slider input, visibility at the view boundary, isolation from other easels, discard and retry, saving through entity synchronization, and the tilt packet formats. In-game visual review is pending.

Version 1.18.2 retires the standalone plaque item and updates the attached plaque reading card. Two disposable Forge GameTests checked item removal, the retired registry mapping, and attached plaque saves. A third GameTest loaded and re-saved a copy of a 1.18.0 world that still listed the old item. Headless rendering checks covered the quoted heading, text colors and wrapping, and multiline descriptions. In-game visual review is pending.

Version 1.19.0 adds the Album grid. Eight disposable Forge GameTests covered reordering from either hand, a full Album and inventory, save and reload, stale requests, and taking out originals. Headless checks covered the 32-thumbnail layout, drag and drop, opening previews, and handling the server response. In-game visual review is pending.

Version 1.19.1 reorganizes Decorations around one combined preview. Headless checks covered the compact and wide layouts, both editor entry points, focus and draft preservation, plaque positioning, and exact artwork crops for split previews. In-game visual review is pending.

Version 1.19.2 adds scroll-wheel zoom and right-drag panning in Decorations. Headless checks covered the configurable step, pointer anchoring, zoom limits, preview clipping, split panels, and independent scrolling in the description box. In-game visual review is pending.

Version 1.19.3 styles plaque titles in yellow italics and removes the quotation marks. Headless checks covered long titles, missing titles and artists, and the colors of the heading and description. In-game visual review is pending.

Version 1.19.4 adds pinning for attached plaque cards. Headless checks covered plaque targeting, retaining the card when looking away, click and hold behavior, the 50-block boundary, and clearing the pin when leaving the world. In-game visual review is pending.

Version 1.19.5 adds four reading-card positions per plaque. Four disposable Forge GameTests covered placed and held paintings, save and reload, split panels, and plaques saved before positions were available. Headless checks covered packet encoding, project formats v1 through v6, the Decorations controls, and card placement on all four wall facings. In-game visual review is pending.

Version 1.19.6 aligns the frame and canvas at their shared edges to close gaps visible from an angle. Headless checks covered all frame styles and widths, both inside and outside trim, and their tiled textures. Oblique ray tests reproduced the openings in 1.19.5 and confirmed that the new geometry closes them. In-game visual review is pending.

Version 1.19.7 keeps hovered and pinned plaque cards visible while chatting. Headless checks covered chat, other menus, click handling, and visibility and pin expiry at the 50-block boundary. In-game visual review is pending.

Version 1.19.8 adds Center to plaque text positions. Headless checks covered the Decorations selector, card alignment on all four wall facings, chat and pin behavior, and round trips through items, walls, packets, and projects. In-game visual review is pending.

Version 1.19.9 starts new paintings in Normal mode and uses 15 canvas brightness, 14 emitted light, and a 5% zoom step as the editor defaults. Headless checks covered fresh imports, held paintings and reopened projects, fresh and legacy settings, and scroll zoom. In-game visual review is pending.

Version 1.19.10 fixes plaque targeting when Minecraft indexes the painting in a higher chunk section than the plaque. Headless checks used Minecraft’s entity sections to cover hover, pin, unpin, and obstruction on 3×6 and 3×16 paintings in all four wall directions. In-game visual review is pending.

The editor toolbar update was tested with the built Forge 1.20.1 JAR in a disposable client. The check opened Crop and Editor, exercised the sun toggle and tool buttons, verified default Crayon, Eyedropper, Undo, and Redo shortcuts, and rebound Line to Shift+L through Settings. The client confirmed that the binding reached the local settings file and that a new plaque defaulted to Center. The toolbar rendered at two GUI scales. The Forge 26.4 source profile also compiled.

A follow-up Forge 1.20.1 client check verified that imported artwork starts on Image with Layer 1 available, reopened projects restore the saved active layer, and clicking Redo restores the undone change. The Redo button disables when the redo history is empty. Undo and Redo fit beside the tools at both checked GUI scales.

The Move and brush-size update passed a disposable Forge 1.20.1 client check. The client set a wider Crayon stroke with the size slider, dragged a rectangle selection, moved its pixels with a live preview, and verified release, cancel, Undo, and Redo. The expanded toolbar rendered at two GUI scales. A separate document check exercised clamping, overlapping translucent moves, and source-backed Image layers.

Wave and Flat Amethyst frames rendered in a disposable Forge 1.20.1 client. The profile control fit at both tested GUI scales, and reopening Decorations retained the selection. Framing combinations passed packed-byte and NBT round trips. Older project versions 1–6 loaded as Wave, and version 7 retained Flat with its other decorations. The painting network protocol changed so multiplayer peers need matching builds.

Pupsilandia’s 1.0.0 build was rebuilt for Minecraft 1.20.1 and Forge 47.4.20 with the revised icons. The packaged JAR matched all 24 GUI and item texture source files. Its compiled classes matched the previously installed build byte for byte. The installed JAR matched the verified build’s SHA-256. In-game review of the revised icons is pending.

The 1.0.0 release matrix contains 12 JARs. All passed isolated client startup on their advertised Minecraft version and loader. The Forge 1.20.1 artifact also passed the editor check for Wave and Flat previews and project persistence. Package checks matched all 24 editor and item textures and verified the expected Java class version. The 1.21.1 NeoForge build starts on 21.1.269, and the 26.4.1 NeoForge build starts on both 26.4.1.5-beta and 26.4.1.7-beta.
