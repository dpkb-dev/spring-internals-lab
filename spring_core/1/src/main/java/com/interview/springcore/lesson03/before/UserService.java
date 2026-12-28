package com.interview.springcore.lesson03.before;

// BEFORE (2016 style, Java 8 syntax): setter cycle, side A. setter-cycle.xml: <property name="account" ref="accountService"/>.
public class UserService {

    AccountService account;

    public void setAccount(AccountService account) {
        this.account = account;
    }
}