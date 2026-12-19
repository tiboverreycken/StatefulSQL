package com.statefulSQL.contract;

import com.tverreycken.statefulsql.ClassFlush;

@ClassFlush
class Item {
    private int val;

    Item(int val){
        this.val = val;
    }

    public int getVal() {
        return val;
    }

    public void setVal(int val) {
        this.val = val;
    }

    public void fail(){
        val += 1;
        throw new AssertionError("expected");
    }
}

@ClassFlush
class SubItem extends Item {
    private int extra = 5;

    SubItem(int val){
        super(val);
    }

    public int getExtra() {
        return extra;
    }
}

@ClassFlush
class EqualItem {
    private final String name;
    private int val = 0;

    EqualItem(String name){
        this.name = name;
    }

    public int getVal() {
        return val;
    }

    public void setVal(int val) {
        this.val = val;
    }

    public String getName() {
        return name;
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof EqualItem other && getName().equals(other.getName());
    }

    @Override
    public int hashCode() {
        return getName().hashCode();
    }
}
