package com.lesha_top1972.basedefense.client.weapon;

/** Continuous art controls. The studio can audition a take without changing live state. */
record CutDirection(float lift,float arc,float fracture) {
    static final CutDirection LIVE=new CutDirection(.8f,.9f,1);
}
