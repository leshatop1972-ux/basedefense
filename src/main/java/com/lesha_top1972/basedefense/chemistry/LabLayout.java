package com.lesha_top1972.basedefense.chemistry;

/** Screen geometry shared by client and server. Unused inventory positions remain in the saved block
 * inventory; only the slots a particular device can actually fill appear in its screen. */
public final class LabLayout {
    public record Point(int x, int y) {}
    public record Layout(Point[] inputs, Point[] outputs, int artX, int artY, int artW, int artH) {}
    public static final int WIDTH=248, HEIGHT=232, INVENTORY_X=44, INVENTORY_Y=150;
    private static final Layout ANALYZER=new Layout(points(23,60),points(208,60),59,32,130,64);
    private static final Layout MORTAR=new Layout(points(30,73),points(200,73),67,30,115,69);
    private static final Layout FILTER=new Layout(points(21,63),grid(166,49,3,2),53,30,101,70);
    private static final Layout CENTRIFUGE=new Layout(points(18,68),grid(150,49,4,2),46,31,96,72);
    private static final Layout FRACTIONATOR=new Layout(points(21,65),grid(166,39,3,3),51,28,104,76);
    private static final Layout REACTION=new Layout(points(23,49,63,74),points(207,61),91,31,101,69);
    private LabLayout() {}
    private static Point[] points(int... coordinates) {
        Point[] result=new Point[coordinates.length/2];
        for(int i=0;i<result.length;i++)result[i]=new Point(coordinates[2*i],coordinates[2*i+1]);
        return result;
    }
    private static Point[] grid(int x,int y,int cols,int rows) {
        Point[] result=new Point[cols*rows];
        for(int i=0;i<result.length;i++)result[i]=new Point(x+(i%cols)*20,y+(i/cols)*20);
        return result;
    }
    public static Layout of(LabEquipment.Kind kind) {
        return switch(kind) {
            case ANALYZER -> ANALYZER; case MORTAR -> MORTAR; case FILTER -> FILTER;
            case CENTRIFUGE -> CENTRIFUGE; case FRACTIONATOR -> FRACTIONATOR; case REACTION -> REACTION;
        };
    }
}
