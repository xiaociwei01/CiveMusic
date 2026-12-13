package com.xiaociwei.civemusic;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

/** 单 Activity 架构的页面基类（页面 = 一个 View） */
public abstract class Page {

    protected final MainActivity host;
    protected View root;

    public Page(MainActivity host) {
        this.host = host;
    }

    public View getRoot() {
        return root;
    }

    /** 创建页面视图（页面自带顶栏） */
    public abstract View onCreateView(LayoutInflater inflater, ViewGroup parent);

    /** 页面显示 / 隐藏 */
    public void onShow() {
    }

    public void onHide() {
    }

    /** 返回键处理，返回 true 表示已消费 */
    public boolean onBack() {
        return false;
    }

    /** 页面标题（底栏/抽屉可用） */
    public String title() {
        return "";
    }
}
