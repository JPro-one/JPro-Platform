module one.jpro.platform.dynamic.css {
    requires transitive javafx.controls;
    requires transitive simplefx.core;
    requires transitive simplefx.wrapping;
    requires transitive scala.library;

    exports one.jpro.platform.css;
    // SimpleFX accesses private @Bind members by reflection
    opens one.jpro.platform.css;
}
