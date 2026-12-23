package quinta;

/** A block that runs on Quint. Light Collectors around it keep it going. */
interface TakesQuint {
    /** Takes what it has room for, and returns how much that was. */
    long accept(long amount);
}
