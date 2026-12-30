package io.github.maxhayim.remoteaccess;

/** String resources by id: the app passes Context::getString, so the classes without Android types stay testable. */
interface Words {
    String get(int id, Object... args);
}
