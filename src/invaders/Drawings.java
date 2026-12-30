package invaders;

/**
 * The pictures of the game, drawn as text: one character per cell, which says how strongly the cell
 * is painted. {@link SpriteBuilder} turns them into sprites, which is where they get their colours.
 *
 * <pre>
 *   #      100%, the contour
 *   *       75%, the fill
 *   X       50%
 *   x       25%
 *   .       15%
 *   space    0%, not painted
 * </pre>
 *
 * Drawings that turn are drawn pointing north, better with an odd width and height so that there is
 * a cell in the centre to turn about. Every row of a drawing has the same length.
 */
final class Drawings {
    /** Hull of the ship, pointing north: solid border, two cells thick to stand the turns, and fainter fill. */
    static final String[] HULL = {
            "      #      ",
            "      #      ",
            "     ###     ",
            "    ##*##    ",
            "   ###*###   ",
            "   ###*###   ",
            "   ###*###   ",
            "  ###***###  ",
            " ###*****### ",
            "###*******###",
            "#############",
            "####     ####",
            "             "
    };

    /** Flame pointing north: a W of fire hanging below the ship. */
    static final String[] FLAME = {
            "         ",
            "         ",
            "#       #",
            "#**   **#",
            "#*  #  *#",
            " # # # # ",
            "  #   #  ",
            "         ",
            "         "
    };

    /** Hot core of the flame, pointing north: an open V. */
    static final String[] FLAME_CORE = {
            "     ",
            "#   #",
            " # # ",
            "  #  ",
            "     "
    };

    /**
     * The invaders, top row of the formation first: two frames each. They never turn, so they are
     * drawn as they look on screen, two cells wide per dot of the original.
     */
    static final String[][][] INVADERS = {
            // One-eyed walker, on two feet
            {{
                    "    ########    ",
                    "  ############  ",
                    "########    ####",
                    "########    ####",
                    "################",
                    "  ##  ######    ",
                    "  ##      ##    ",
                    "  ##      ##    ",
                    "  ##      ##    ",
                    "  ######  ######"
            }, {
                    "    ########    ",
                    "  ############  ",
                    "########    ####",
                    "########    ####",
                    "################",
                    "  ##  ######    ",
                    "  ##      ##    ",
                    "  ##      ##    ",
                    "  ##      ##    ",
                    "####    ####    "
            }},
            // Long-armed one, with its arms hanging
            {{
                    "    ########    ",
                    "  ############  ",
                    "  ##  ####  ##  ",
                    "################",
                    "##  ##    ##  ##",
                    "##    ####    ##",
                    "##    ####    ##",
                    "##  ##    ##  ##",
                    "##  ##    ##  ##",
                    "##  ##    ##  ##"
            }, {
                    "    ########    ",
                    "  ############  ",
                    "  ##  ####  ##  ",
                    "################",
                    "##  ##    ##  ##",
                    "##    ####    ##",
                    "##    ####    ##",
                    "##  ##    ##  ##",
                    "  ####    ####  ",
                    "    ##    ##    "
            }},
            // Crab, opening and closing its legs
            {{
                    "    ########    ",
                    "  ############  ",
                    "######  ##  ####",
                    "  ############  ",
                    "    ########    ",
                    "    ##    ##    ",
                    "    ##    ##    ",
                    "  ##        ##  ",
                    "  ##        ##  ",
                    "##            ##"
            }, {
                    "    ########    ",
                    "  ############  ",
                    "######  ##  ####",
                    "  ############  ",
                    "    ########    ",
                    "    ##    ##    ",
                    "  ##        ##  ",
                    "  ##        ##  ",
                    "    ##    ##    ",
                    "    ##    ##    "
            }},
            // Horned one, with crooked antennae
            {{
                    "              ##",
                    "  ##        ##  ",
                    "##  ##    ##    ",
                    "##    ####      ",
                    "    ##########  ",
                    "  ####  ##  ####",
                    "  ############  ",
                    "  ############  ",
                    "  ##        ##  ",
                    "######    ######"
            }, {
                    "##              ",
                    "  ##        ##  ",
                    "    ##    ##  ##",
                    "      ####    ##",
                    "  ##########    ",
                    "####  ##  ####  ",
                    "  ############  ",
                    "  ############  ",
                    "  ##        ##  ",
                    "  ####    ####  "
            }},
            // Dancer, raising and lowering its arms
            {{
                    "##            ##",
                    "##            ##",
                    "##  ##    ##  ##",
                    "##  ########  ##",
                    "  ##  ####  ##  ",
                    "      ####      ",
                    "      ####      ",
                    "      ####      ",
                    "    ##    ##    ",
                    "####        ####"
            }, {
                    "                ",
                    "                ",
                    "    ##    ##    ",
                    "    ########    ",
                    "  ##  ####  ##  ",
                    "##    ####    ##",
                    "##    ####    ##",
                    "      ####      ",
                    "    ##    ##    ",
                    "    ##    ##    "
            }},
            // Runner, swinging its legs to each side
            {{
                    "      ####      ",
                    "  ##  ####  ##  ",
                    "####  ####  ####",
                    "################",
                    "  ##        ##  ",
                    "  ##        ##  ",
                    "  ##        ##  ",
                    "  ##      ##    ",
                    "##      ##      ",
                    "##    ##        "
            }, {
                    "      ####      ",
                    "  ##  ####  ##  ",
                    "####  ####  ####",
                    "################",
                    "  ##        ##  ",
                    "  ##        ##  ",
                    "  ##        ##  ",
                    "    ##      ##  ",
                    "      ##      ##",
                    "        ##    ##"
            }}
    };

    /** Fuel tank, with the shape of the bunkers of the 1978 arcade machine. */
    static final String[] FUEL_TANK = {
            "    ########    ",
            "    ########    ",
            "  ############  ",
            "  ############  ",
            "  ############  ",
            "  ############  ",
            "  ############  ",
            "  ############  ",
            "################",
            "################",
            "################",
            "################",
            "################",
            "####        ####",
            "####        ####"
    };

    /**
     * What is left of an invader when it is hit: eight rays that shrink towards the centre, long,
     * then short, and a bubble at the end. As big as an invader, with dots of two by two cells.
     */
    static final String[][] EXPLOSION = {{
            "        ##        ",
            "        ##        ",
            "  ##    ##    ##  ",
            "  ##    ##    ##  ",
            "    ##  ##  ##    ",
            "    ##  ##  ##    ",
            "                  ",
            "                  ",
            "######      ######",
            "######      ######",
            "                  ",
            "                  ",
            "    ##  ##  ##    ",
            "    ##  ##  ##    ",
            "  ##    ##    ##  ",
            "  ##    ##    ##  ",
            "        ##        ",
            "        ##        "
            }, {
            "      ##      ",
            "      ##      ",
            "  ##  ##  ##  ",
            "  ##  ##  ##  ",
            "              ",
            "              ",
            "####      ####",
            "####      ####",
            "              ",
            "              ",
            "  ##  ##  ##  ",
            "  ##  ##  ##  ",
            "      ##      ",
            "      ##      "
            }, {
            "  ##  ",
            "  ##  ",
            "##  ##",
            "##  ##",
            "  ##  ",
            "  ##  "
            }};

    /** Bullet of the ship, pointing north: a stick. */
    static final String[] BULLET = {
            "   #   ",
            "   #   ",
            "   #   ",
            "   #   ",
            "   #   ",
            "   #   ",
            "   #   "
    };

    /** Bullet of an invader, pointing north: a stick as thick as the dots of the invader. */
    static final String[] INVADER_BULLET = {
            "   ##   ",
            "   ##   ",
            "   ##   ",
            "   ##   ",
            "   ##   ",
            "   ##   ",
            "   ##   ",
            "   ##   "
    };

    /** Mine of an invader, a ball with four spikes, with its fill half transparent. */
    static final String[] MINE_FILLED = {
            "     #     ",
            "     #     ",
            "    ###    ",
            "   #xxx#   ",
            "  #xxxxx#  ",
            "###xxxxx###",
            "  #xxxxx#  ",
            "   #xxx#   ",
            "    ###    ",
            "     #     ",
            "     #     "
    };

    /** The same mine, empty: it blinks from one to the other. */
    static final String[] MINE_HOLLOW = {
            "     #     ",
            "     #     ",
            "    ###    ",
            "   #   #   ",
            "  #     #  ",
            "###     ###",
            "  #     #  ",
            "   #   #   ",
            "    ###    ",
            "     #     ",
            "     #     "
    };

    /** A mine that explodes: a flash, a ring, the ring broken and its sparks. */
    static final String[][] MINE_EXPLOSION = {{
            " #### ",
            "######",
            "######",
            "######",
            "######",
            " #### "
            }, {
            "   ####   ",
            " ######## ",
            " ###  ### ",
            "###    ###",
            "##      ##",
            "##      ##",
            "###    ###",
            " ###  ### ",
            " ######## ",
            "   ####   "
            }, {
            "     ###     ",
            "  ##     ##  ",
            " ##       ## ",
            " #         # ",
            "             ",
            "#           #",
            "#           #",
            "#           #",
            "             ",
            " #         # ",
            " ##       ## ",
            "  ##     ##  ",
            "     ###     "
            }, {
            "       #       ",
            "   #       #   ",
            "               ",
            " #           # ",
            "               ",
            "               ",
            "               ",
            "#             #",
            "               ",
            "               ",
            "               ",
            " #           # ",
            "               ",
            "   #       #   ",
            "       #       "
            }};

    /**
     * Shield that covers an invader or the ship, an oval a little bigger: as it grows, it can be seen
     * through less.
     */
    static final String[][] OVAL_SHIELD = {{
            "       xxxxxxx       ",
            "    xxx.......xxx    ",
            "   x.............x   ",
            "  x...............x  ",
            " x.................x ",
            "x...................x",
            "x...................x",
            "x...................x",
            "x...................x",
            "x...................x",
            " x.................x ",
            "  x...............x  ",
            "   x.............x   ",
            "    xxx.......xxx    ",
            "       xxxxxxx       "
            }, {
            "        XXXXXXX        ",
            "     XXXxxxxxxxXXX     ",
            "    XxxxxxxxxxxxxxX    ",
            "  XXxxxxxxxxxxxxxxxXX  ",
            " XxxxxxxxxxxxxxxxxxxxX ",
            " XxxxxxxxxxxxxxxxxxxxX ",
            "XxxxxxxxxxxxxxxxxxxxxxX",
            "XxxxxxxxxxxxxxxxxxxxxxX",
            "XxxxxxxxxxxxxxxxxxxxxxX",
            "XxxxxxxxxxxxxxxxxxxxxxX",
            "XxxxxxxxxxxxxxxxxxxxxxX",
            " XxxxxxxxxxxxxxxxxxxxX ",
            " XxxxxxxxxxxxxxxxxxxxX ",
            "  XXxxxxxxxxxxxxxxxXX  ",
            "    XxxxxxxxxxxxxxX    ",
            "     XXXxxxxxxxXXX     ",
            "        XXXXXXX        "
            }, {
            "         *******         ",
            "      ***XXXXXXX***      ",
            "    **XXXXXXXXXXXXX**    ",
            "   *XXXXXXXXXXXXXXXXX*   ",
            "  *XXXXXXXXXXXXXXXXXXX*  ",
            " *XXXXXXXXXXXXXXXXXXXXX* ",
            " *XXXXXXXXXXXXXXXXXXXXX* ",
            "*XXXXXXXXXXXXXXXXXXXXXXX*",
            "*XXXXXXXXXXXXXXXXXXXXXXX*",
            "*XXXXXXXXXXXXXXXXXXXXXXX*",
            "*XXXXXXXXXXXXXXXXXXXXXXX*",
            "*XXXXXXXXXXXXXXXXXXXXXXX*",
            " *XXXXXXXXXXXXXXXXXXXXX* ",
            " *XXXXXXXXXXXXXXXXXXXXX* ",
            "  *XXXXXXXXXXXXXXXXXXX*  ",
            "   *XXXXXXXXXXXXXXXXX*   ",
            "    **XXXXXXXXXXXXX**    ",
            "      ***XXXXXXX***      ",
            "         *******         "
            }};

    /** Ray that an invader sends down to shield the one below, in its two shapes. */
    static final String[][] SHIELD_RAY = {{
            "  ##   ",
            "   ##  ",
            "    ## ",
            "   ##  ",
            "  ##   ",
            " ##    ",
            "  ##   ",
            "   ##  ",
            "    ## ",
            "   ##  ",
            "  ##   ",
            " ##    ",
            "  ##   "
            }, {
            "   ##  ",
            "  ##   ",
            " ##    ",
            "  ##   ",
            "   ##  ",
            "    ## ",
            "   ##  ",
            "  ##   ",
            " ##    ",
            "  ##   ",
            "   ##  ",
            "    ## ",
            "   ##  "
            }};

    /** One column of the bar that shows the fuel left. */
    static final String[] FUEL_BAR = {
            "#",
            "#",
            "#"
    };

    /** What is read when a level begins, before its number. */
    static final String[] LEVEL = {
            "#     ##### #   # ##### #    ",
            "#     #     #   # #     #    ",
            "#     #     #   # #     #    ",
            "#     ####  #   # ####  #    ",
            "#     #     #   # #     #    ",
            "#     #      # #  #     #    ",
            "##### #####   #   ##### #####"
    };

    /** What is read at the end. */
    static final String[] GAME_OVER = {
            " ###   ###  #   # #####      ###  #   # ##### #### ",
            "#   # #   # ## ## #         #   # #   # #     #   #",
            "#     #   # # # # #         #   # #   # #     #   #",
            "# ### ##### # # # ####      #   # #   # ####  #### ",
            "#   # #   # #   # #         #   # #   # #     # #  ",
            "#   # #   # #   # #         #   #  # #  #     #  # ",
            " #### #   # #   # #####      ###    #   ##### #   #"
    };

    /** The ten digits, each one at the position of its value. */
    static final String[][] DIGITS = {{
            " ### ",
            "#   #",
            "#   #",
            "#   #",
            "#   #",
            "#   #",
            " ### "
            }, {
            "  #  ",
            " ##  ",
            "  #  ",
            "  #  ",
            "  #  ",
            "  #  ",
            " ### "
            }, {
            " ### ",
            "#   #",
            "    #",
            "   # ",
            "  #  ",
            " #   ",
            "#####"
            }, {
            " ### ",
            "#   #",
            "    #",
            "  ## ",
            "    #",
            "#   #",
            " ### "
            }, {
            "   # ",
            "  ## ",
            " # # ",
            "#  # ",
            "#####",
            "   # ",
            "   # "
            }, {
            "#####",
            "#    ",
            "#### ",
            "    #",
            "    #",
            "#   #",
            " ### "
            }, {
            " ### ",
            "#    ",
            "#    ",
            "#### ",
            "#   #",
            "#   #",
            " ### "
            }, {
            "#####",
            "    #",
            "   # ",
            "  #  ",
            "  #  ",
            "  #  ",
            "  #  "
            }, {
            " ### ",
            "#   #",
            "#   #",
            " ### ",
            "#   #",
            "#   #",
            " ### "
            }, {
            " ### ",
            "#   #",
            "#   #",
            " ####",
            "    #",
            "    #",
            " ### "
            }};

    private Drawings() {
        // Drawings only.
    }
}
