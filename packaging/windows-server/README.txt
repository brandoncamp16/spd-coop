spd-coop server for Windows
===========================

Runs games for others to join, with nobody playing on this computer. This
download has no game files in it. You need the official Windows or Java release
of Shattered Pixel Dungeon 4.0.4 from its GitHub page.

1. Unzip the game and this server into separate folders.
2. Double-click start-server.bat and choose the game's folder.
3. Type "stop", change server.txt as you like, and start again. Until it says
   "open = yes", only this computer can join.

Players need the spd-coop mod, not this download. They click Multiplayer, enter
your address, and then "Join game" or "List games".

server.txt also has the rules of playing together: how soon enemies come back,
rewards for every hero, tougher bosses, and a public dungeon that goes on.

Type "help" for the commands. Every game is saved once a minute and when the
server stops: type "stop", or close the window. Heroes and the runs they are in
are in the folder "saves", and bans.txt says who may not join.

Type "op NAME" to make a player who has joined an operator. Operators can remove
players in the waiting screen, and type the same commands in the chat with a
slash in front, such as "/kick NAME" or "/ban NAME". "deop NAME" ends that.
Operators are kept in ops.txt.

The connection is not encrypted, and neither are the passwords in server.txt.

This is an unofficial mod. Please do not send bug reports about it to the
game's developer. Licence: GPL-3.0-or-later.
