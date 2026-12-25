/*
 * Carried over from maxgamer134's Legacy Connector fork (branch content-changes, MIT): loader/.../transform/compat/ports/PortFix.
 */
package org.kylepitcock.legacyconnector.extras.ports.patch;

import org.objectweb.asm.tree.ClassNode;

/**
 * One fix of one class of a mod. {@link #apply} must check the whole shape it changes before changing anything and return false (leaving
 * the class untouched) when the shape is not there, so another version of the mod is never half patched.
 */
public record PortFix(String owner, String note, Body body) {
    @FunctionalInterface
    public interface Body {
        boolean apply(ClassNode node, Asm asm);
    }

    public boolean apply(ClassNode node) {
        return body.apply(node, new Asm(node));
    }

    /** {@code owner} in internal form, from a dotted or slashed name. */
    public static PortFix of(String owner, String note, Body body) {
        return new PortFix(owner.replace('.', '/'), note, body);
    }
}
