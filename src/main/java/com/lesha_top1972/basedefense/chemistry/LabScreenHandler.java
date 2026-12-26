package com.lesha_top1972.basedefense.chemistry;

import net.minecraft.entity.player.*;
import net.minecraft.inventory.*;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.*;
import net.minecraft.screen.slot.Slot;
import net.minecraft.server.network.ServerPlayerEntity;
import org.jetbrains.annotations.Nullable;

public final class LabScreenHandler extends ScreenHandler {
    public static final int W = 248, H = 224, INV_X = 44, INV_Y = 142;
    private final Inventory inventory;
    private final PropertyDelegate props;
    @Nullable private final LabBlockEntity entity;
    public LabScreenHandler(int id, PlayerInventory player) {
        this(id,player,new SimpleInventory(LabBlockEntity.SIZE),null,new ArrayPropertyDelegate(4));
    }
    public LabScreenHandler(int id, PlayerInventory player, LabBlockEntity entity) {
        this(id,player,entity,entity,new PropertyDelegate() {
            public int get(int i) { return switch(i) { case 0 -> entity.kind().ordinal(); case 1 -> entity.remaining(); case 2 -> entity.total(); case 3 -> entity.status(); default -> 0; }; }
            public void set(int i,int n) {}
            public int size() { return 4; }
        });
    }
    private LabScreenHandler(int id, PlayerInventory player, Inventory inventory, @Nullable LabBlockEntity entity, PropertyDelegate props) {
        super(LabEquipment.SCREEN,id);
        this.inventory=inventory; this.entity=entity; this.props=props;
        checkSize(inventory, LabBlockEntity.SIZE); addProperties(props);
        addSlot(new InputSlot(0,24,53)); addSlot(new InputSlot(1,64,53));
        for(int i=0;i<LabBlockEntity.SIZE-LabBlockEntity.FIRST_OUTPUT;i++)
            addSlot(new Slot(inventory,i+LabBlockEntity.FIRST_OUTPUT,123+(i%6)*19,43+(i/6)*19) {
                @Override public boolean canInsert(ItemStack stack) { return false; }
                @Override public boolean canTakeItems(PlayerEntity player) { return !busy(); }
            });
        for(int row=0;row<3;row++) for(int col=0;col<9;col++)
            addSlot(new Slot(player,col+row*9+9,INV_X+col*18,INV_Y+row*18));
        for(int col=0;col<9;col++) addSlot(new Slot(player,col,INV_X+col*18,INV_Y+58));
    }
    private class InputSlot extends Slot {
        InputSlot(int idx,int x,int y){ super(LabScreenHandler.this.inventory,idx,x,y); }
        @Override public boolean canInsert(ItemStack stack) { return !busy() && LabBlockEntity.accepts(kind(),getIndex(),stack); }
        @Override public boolean canTakeItems(PlayerEntity player) { return !busy(); }
    }
    public LabEquipment.Kind kind() { return LabEquipment.Kind.values()[Math.max(0,Math.min(LabEquipment.Kind.values().length-1,props.get(0)))]; }
    public boolean busy() { return props.get(1)>0; }
    public int remaining() { return props.get(1); }
    public int duration() { return props.get(2); }
    public int status() { return props.get(3); }
    @Override public boolean canUse(PlayerEntity player) { return inventory.canPlayerUse(player); }
    @Override public boolean onButtonClick(PlayerEntity player,int id) {
        return id==0 && entity!=null && player instanceof ServerPlayerEntity server && canUse(player) && entity.start(server);
    }
    @Override public ItemStack quickMove(PlayerEntity player,int index) {
        if(index<0 || index>=slots.size()) return ItemStack.EMPTY;
        Slot slot=slots.get(index);
        if(!slot.hasStack() || !slot.canTakeItems(player)) return ItemStack.EMPTY;
        ItemStack stack=slot.getStack(), original=stack.copy();
        if(index<LabBlockEntity.SIZE) {
            if(!insertItem(stack,LabBlockEntity.SIZE,slots.size(),true)) return ItemStack.EMPTY;
        } else {
            boolean moved=false;
            for(int i=0;i<2;i++) {
                if(slots.get(i).canInsert(stack) && insertItem(stack,i,i+1,false)) { moved=true; if(stack.isEmpty()) break; }
            }
            if(!moved) return ItemStack.EMPTY;
        }
        if(stack.isEmpty()) slot.setStack(ItemStack.EMPTY); else slot.markDirty();
        if(stack.getCount()==original.getCount()) return ItemStack.EMPTY;
        slot.onTakeItem(player,stack); return original;
    }
}
