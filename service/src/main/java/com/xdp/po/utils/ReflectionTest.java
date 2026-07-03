package com.xdp.po.utils;

import java.lang.reflect.Method;
import java.lang.reflect.Field;

public class ReflectionTest {
    public static void main(String[] args) {
        try {
            printClass(Class.forName("com.xdp.scm_inv.sdk.utils.IdCollector"));
            printClass(Class.forName("com.xdp.scm_inv.sdk.dto.ItemDTO"));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void printClass(Class<?> clazz) {
        System.out.println("========================================");
        System.out.println("Class: " + clazz.getName());
        System.out.println("Fields:");
        for (Field f : clazz.getDeclaredFields()) {
            System.out.println("  " + f.getType().getSimpleName() + " " + f.getName());
        }
        System.out.println("Methods:");
        for (Method m : clazz.getDeclaredMethods()) {
            System.out.print("  " + m.getReturnType().getSimpleName() + " " + m.getName() + "(");
            Class<?>[] params = m.getParameterTypes();
            for (int i = 0; i < params.length; i++) {
                System.out.print(params[i].getSimpleName());
                if (i < params.length - 1) System.out.print(", ");
            }
            System.out.println(")");
        }
    }
}
