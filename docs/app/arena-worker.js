"use strict";
// Looks for the arena's rail off the page's thread, so that the page does not freeze while it works.
importScripts("core.js");
onmessage = e => postMessage(ArenaDetector.find(e.data.luma, e.data.size, e.data.green));
