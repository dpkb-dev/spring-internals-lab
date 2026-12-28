package com.interview.springcore.lesson03.before;

// BEFORE (2016 style, Java 8 syntax): setter cycle, side B. setter-cycle.xml: <property name="user" ref="userService"/>.
public class AccountService {

    UserService user;

    public void setUser(UserService user) {
        this.user = user;
    }
}