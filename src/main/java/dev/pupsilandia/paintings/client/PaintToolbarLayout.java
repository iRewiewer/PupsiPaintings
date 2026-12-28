package dev.pupsilandia.paintings.client;

record PaintToolbarLayout(int toolWidth, int toolGap, int toolColumns, boolean sizeOnToolRow) {
    static final int HISTORY_WIDTH = 44;
    static final int SIZE_WIDTH = 76;
    static final int COMPACT_SIZE_WIDTH = 54;
    private static final int GROUP_GAP = 6;
    private static final int STANDARD_TOOL_WIDTH = 20;
    private static final int COMPACT_TOOL_WIDTH = 18;
    private static final int MIN_TOOL_GAP = 2;
    private static final int MAX_TOOL_GAP = 4;

    static PaintToolbarLayout fit(int insideWidth, int toolCount) {
        int toolArea = insideWidth - HISTORY_WIDTH - GROUP_GAP;
        int standardRow = toolCount * STANDARD_TOOL_WIDTH + (toolCount - 1) * MIN_TOOL_GAP;
        boolean sizeOnToolRow = toolArea >= standardRow + SIZE_WIDTH + GROUP_GAP;
        if (sizeOnToolRow) {
            toolArea -= SIZE_WIDTH + GROUP_GAP;
        }
        int toolWidth = toolArea >= standardRow ? STANDARD_TOOL_WIDTH : COMPACT_TOOL_WIDTH;
        int availableGap = (toolArea - toolCount * toolWidth) / (toolCount - 1);
        int toolGap = Math.max(MIN_TOOL_GAP, Math.min(MAX_TOOL_GAP, availableGap));
        int columns = Math.max(1, (toolArea + toolGap) / (toolWidth + toolGap));
        return new PaintToolbarLayout(toolWidth, toolGap, columns, sizeOnToolRow);
    }

    int zoomRight(int right) {
        return sizeOnToolRow ? right : right - COMPACT_SIZE_WIDTH - GROUP_GAP;
    }
}
