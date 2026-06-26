/**
 * earth - a project to visualize global air data.
 *
 * Copyright (c) 2014 Cameron Beccario
 * The MIT License - http://opensource.org/licenses/MIT
 *
 * https://github.com/cambecc/earth
 */
(function () {
    "use strict";

    var SECOND = 1000;
    var MINUTE = 60 * SECOND;
    var HOUR = 60 * MINUTE;
    var MAX_TASK_TIME = 100;                  // amount of time before a task yields control (millis) - Increased for background
    var MIN_SLEEP_TIME = 0;                  // amount of time a task waits before resuming (millis) - Reduced for background
    var MIN_MOVE = 4;                         // slack before a drag operation beings (pixels)
    var MOVE_END_WAIT = 50;                 // time to wait for a move operation to be considered done (millis) - Reduced

    var OVERLAY_ALPHA = Math.floor(0.4 * 255);  // overlay transparency (on scale [0, 255])
    var INTENSITY_SCALE_STEP = 10;            // step size of particle intensity color scale
    var MAX_PARTICLE_AGE = 100;               // max number of frames a particle is drawn before regeneration
    var PARTICLE_LINE_WIDTH = 1.0;            // line width of a drawn particle
    var PARTICLE_MULTIPLIER = 7;              // particle count scalar (completely arbitrary--this values looks nice)
    if (d3.select("body").classed("background-mode")) {
        PARTICLE_MULTIPLIER = 2;              // Reduce particles in background mode for performance
    }
    var PARTICLE_REDUCTION = 0.75;            // reduce particle count to this much of normal for mobile devices
    var FRAME_RATE = 20;                      // desired milliseconds per frame

    var NULL_WIND_VECTOR = [NaN, NaN, null];  // singleton for undefined location outside the vector field [u, v, mag]
    var HOLE_VECTOR = [NaN, NaN, null];       // singleton that signifies a hole in the vector field
    var TRANSPARENT_BLACK = [0, 0, 0, 0];     // singleton 0 rgba
    var REMAINING = "▫▫▫▫▫▫▫▫▫▫▫▫▫▫▫▫▫▫▫▫▫▫";   // glyphs for remaining progress bar
    var COMPLETED = "▪▪▪▪▪▪▪▪▪▪▪▪▪▪▪▪▪▪▪▪▪▪";   // glyphs for completed progress bar

    var view = µ.view();
    var log = µ.log();

    /**
     * An object to display various types of messages to the user.
     */
    var report = function () {
        var s = d3.select("#status"), p = d3.select("#progress"), total = REMAINING.length;
        return {
            status: function (msg) {
                return s.classed("bad") ? s : s.text(msg);  // errors are sticky until reset
            },
            error: function (err) {
                var msg = err.status ? err.status + " " + err.message : err;
                switch (err.status) {
                    case -1: msg = "Server Down"; break;
                    case 404: msg = "No Data"; break;
                }
                log.error(err);
                return s.classed("bad", true).text(msg);
            },
            reset: function () {
                return s.classed("bad", false).text("");
            },
            progress: function (amount) {  // amount of progress to report in the range [0, 1]
                if (0 <= amount && amount < 1) {
                    var i = Math.ceil(amount * total);
                    var bar = COMPLETED.substr(0, i) + REMAINING.substr(0, total - i);
                    return p.classed("invisible", false).text(bar);
                }
                return p.classed("invisible", true).text("");  // progress complete
            }
        };
    }();

    function newAgent() {
        return µ.newAgent().on({ "reject": report.error, "fail": report.error });
    }

    // Construct the page's main internal components:

    var configuration =
        µ.buildConfiguration(globes, products.overlayTypes);  // holds the page's current configuration settings
    var inputController = buildInputController();             // interprets drag/zoom operations
    var meshAgent = newAgent();      // map data for the earth
    var globeAgent = newAgent();     // the model of the globe
    var gridAgent = newAgent();      // the grid of weather data
    var rendererAgent = newAgent();  // the globe SVG renderer
    var fieldAgent = newAgent();     // the interpolated wind vector field
    var animatorAgent = newAgent();  // the wind animator
    var overlayAgent = newAgent();   // color overlay over the animation

    /**
     * The input controller is an object that translates move operations (drag and/or zoom) into mutations of the
     * current globe's projection, and emits events so other page components can react to these move operations.
     *
     * D3's built-in Zoom behavior is used to bind to the document's drag/zoom events, and the input controller
     * interprets D3's events as move operations on the globe. This method is complicated due to the complex
     * event behavior that occurs during drag and zoom.
     *
     * D3 move operations usually occur as "zoomstart" -> ("zoom")* -> "zoomend" event chain. During "zoom" events
     * the scale and mouse may change, implying a zoom or drag operation accordingly. These operations are quite
     * noisy. What should otherwise be one smooth continuous zoom is usually comprised of several "zoomstart" ->
     * "zoom" -> "zoomend" event chains. A debouncer is used to eliminate the noise by waiting a short period of
     * time to ensure the user has finished the move operation.
     *
     * The "zoom" events may not occur; a simple click operation occurs as: "zoomstart" -> "zoomend". There is
     * additional logic for other corner cases, such as spurious drags which move the globe just a few pixels
     * (most likely unintentional), and the tendency for some touch devices to issue events out of order:
     * "zoom" -> "zoomstart" -> "zoomend".
     *
     * This object emits clean "moveStart" -> ("move")* -> "moveEnd" events for move operations, and "click" events
     * for normal clicks. Spurious moves emit no events.
     */
    function buildInputController() {
        var globe, op = null;

        /**
         * @returns {Object} an object to represent the state for one move operation.
         */
        function newOp(startMouse, startScale) {
            return {
                type: "click",  // initially assumed to be a click operation
                startMouse: startMouse,
                startScale: startScale,
                manipulator: globe.manipulator(startMouse, startScale)
            };
        }

        var zoom = d3.behavior.zoom()
            .on("zoomstart", function () {
                op = op || newOp(d3.mouse(this), zoom.scale());  // a new operation begins
            })
            .on("zoom", function () {
                var currentMouse = d3.mouse(this), currentScale = d3.event.scale;
                op = op || newOp(currentMouse, 1);  // Fix bug on some browsers where zoomstart fires out of order.
                if (op.type === "click" || op.type === "spurious") {
                    var distanceMoved = µ.distance(currentMouse, op.startMouse);
                    if (currentScale === op.startScale && distanceMoved < MIN_MOVE) {
                        // to reduce annoyance, ignore op if mouse has barely moved and no zoom is occurring
                        op.type = distanceMoved > 0 ? "click" : "spurious";
                        return;
                    }
                    dispatch.trigger("moveStart");
                    op.type = "drag";
                }
                if (currentScale != op.startScale) {
                    op.type = "zoom";  // whenever a scale change is detected, (stickily) switch to a zoom operation
                }

                // when zooming, ignore whatever the mouse is doing--really cleans up behavior on touch devices
                op.manipulator.move(op.type === "zoom" ? null : currentMouse, currentScale);
                dispatch.trigger("move");
            })
            .on("zoomend", function () {
                op.manipulator.end();
                if (op.type === "click") {
                    dispatch.trigger("click", op.startMouse, globe.projection.invert(op.startMouse) || []);
                }
                else if (op.type !== "spurious") {
                    signalEnd();
                }
                op = null;  // the drag/zoom/click operation is over
            });

        var signalEnd = _.debounce(function () {
            if (!op || op.type !== "drag" && op.type !== "zoom") {
                configuration.save({ orientation: globe.orientation() }, { source: "moveEnd" });
                dispatch.trigger("moveEnd");
            }
        }, MOVE_END_WAIT);  // wait for a bit to decide if user has stopped moving the globe

        d3.select("#display").call(zoom);
        d3.select("#show-location").on("click", function () {
            if (navigator.geolocation) {
                report.status("Finding current position...");
                navigator.geolocation.getCurrentPosition(function (pos) {
                    report.status("");
                    var coord = [pos.coords.longitude, pos.coords.latitude], rotate = globe.locate(coord);
                    if (rotate) {
                        globe.projection.rotate(rotate);
                        configuration.save({ orientation: globe.orientation() });  // triggers reorientation
                    }
                    dispatch.trigger("click", globe.projection(coord), coord);
                }, log.error);
            }
        });

        function reorient() {
            // Robustly find options: usually arguments[2] in Backbone events (model, value, options),
            // but legacy code used arguments[3]. Check both.
            var options = arguments[2] || arguments[3] || {};

            if (!globe || options.source === "moveEnd") {
                // reorientation occurred because the user just finished a move operation, so globe is already
                // oriented correctly.
                return;
            }
            if (options.source === "autorotate") {
                globe.orientation(configuration.get("orientation"), view);
                zoom.scale(globe.projection.scale());
                // Trigger moveEnd to redraw (render) without the heavy moveStart (mesh switch)
                // Pass options to allow listeners to distinguish auto-rotation
                dispatch.trigger("moveEnd", options);
                return;
            }
            dispatch.trigger("moveStart");
            globe.orientation(configuration.get("orientation"), view);
            zoom.scale(globe.projection.scale());
            dispatch.trigger("moveEnd", options);
        }

        var dispatch = _.extend({
            globe: function (_) {
                if (_) {
                    globe = _;
                    zoom.scaleExtent(globe.scaleExtent());
                    reorient();
                }
                return _ ? this : globe;
            }
        }, Backbone.Events);
        return dispatch.listenTo(configuration, "change:orientation", reorient);
    }

    /**
     * @param resource the GeoJSON resource's URL
     * @returns {Object} a promise for GeoJSON topology features: {boundaryLo:, boundaryHi:}
     */
    function buildMesh(resource) {
        var cancel = this.cancel;
        report.status("Downloading...");
        return µ.loadJson(resource).then(function (topo) {
            if (cancel.requested) return null;
            log.time("building meshes");
            var o = topo.objects;
            var coastLo = topojson.feature(topo, µ.isMobile() ? o.coastline_tiny : o.coastline_110m);
            var coastHi = topojson.feature(topo, µ.isMobile() ? o.coastline_110m : o.coastline_50m);
            var lakesLo = topojson.feature(topo, µ.isMobile() ? o.lakes_tiny : o.lakes_110m);
            var lakesHi = topojson.feature(topo, µ.isMobile() ? o.lakes_110m : o.lakes_50m);
            log.timeEnd("building meshes");
            return {
                coastLo: coastLo,
                coastHi: coastHi,
                lakesLo: lakesLo,
                lakesHi: lakesHi
            };
        });
    }

    /**
     * @param {String} projectionName the desired projection's name.
     * @returns {Object} a promise for a globe object.
     */
    function buildGlobe(projectionName) {
        var builder = globes.get(projectionName);
        if (!builder) {
            return when.reject("Unknown projection: " + projectionName);
        }
        return when(builder(view));
    }

    // Some hacky stuff to ensure only one download can be in progress at a time.
    var downloadsInProgress = 0;

    function buildGrids() {
        report.status("Downloading...");
        log.time("build grids");

        var attr = _.clone(configuration.attributes);
        // Optimize download size in HD mode by requesting only visible area
        if (attr.hd) {
            var globe = globeAgent.value();
            if (globe) {
                var p = globe.projection;
                // Sample points: corners and midpoints of edges + center
                var points = [
                    [0, 0], [view.width / 2, 0], [view.width, 0],
                    [view.width, view.height / 2], [view.width, view.height],
                    [view.width / 2, view.height], [0, view.height], [0, view.height / 2],
                    [view.width / 2, view.height / 2]
                ];

                var lons = [], lats = [];
                points.forEach(function (pt) {
                    var c = p.invert(pt);
                    if (c && !isNaN(c[0]) && !isNaN(c[1])) {
                        lons.push(c[0]);
                        lats.push(c[1]);
                    }
                });

                if (lons.length > 0) {
                    var north = d3.max(lats);
                    var south = d3.min(lats);
                    var east = d3.max(lons);
                    var west = d3.min(lons);

                    // Add padding
                    north = Math.min(90, north + 2);
                    south = Math.max(-90, south - 2);

                    // Dateline check: if span > 180, likely crossing dateline.
                    // In that case, request full longitude width to be safe (backend handles logic simpler)
                    if (east - west > 180) {
                        west = -180;
                        east = 180;
                    } else {
                        west = Math.max(-180, west - 2);
                        east = Math.min(180, east + 2);
                    }

                    attr.bounds = { north: north, south: south, east: east, west: west };
                }
            }
        }

        var cancel = this.cancel;
        downloadsInProgress++;

        var productList = products.productsFor(attr);

        // 加载所有产品
        var loaded = when.map(productList, function (product) {
            return product.load(cancel);
        });
        return when.all(loaded).then(function (products) {
            log.time("build grids");
            return { primaryGrid: products[0], overlayGrid: products[1] || products[0] };
        }).ensure(function () {
            downloadsInProgress--;
        });
    }

    /**
     * Modifies the configuration to navigate to the chronologically next or previous data layer.
     */
    function navigate(step) {
        // Calculate next date based on CURRENT CONFIGURATION to allow rapid navigation
        var currentDateStr = configuration.get("date");
        var currentHourStr = configuration.get("hour") || "0000";
        var currentDate;

        if (currentDateStr === "current") {
            var now = new Date();
            var hourIndex = Math.floor(now.getUTCHours() / 6);
            currentDate = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), now.getUTCDate(), hourIndex * 6));
        } else {
            var parts = currentDateStr.split("/");
            currentDate = new Date(Date.UTC(+parts[0], parts[1] - 1, +parts[2], +currentHourStr.substr(0, 2)));
        }

        // step=1 -> 6 hours, step=10 -> 24 hours (4*6)
        var offset = (step > 1 ? 4 : step < -1 ? -4 : step) * 6;
        var nextDate = new Date(currentDate);
        nextDate.setHours(nextDate.getHours() + offset);

        var nextDateStr = [
            nextDate.getUTCFullYear(),
            µ.zeroPad(nextDate.getUTCMonth() + 1, 2),
            µ.zeroPad(nextDate.getUTCDate(), 2)
        ].join("/");
        var nextHourStr = µ.zeroPad(nextDate.getUTCHours(), 2) + "00";

        configuration.save({ date: nextDateStr, hour: nextHourStr });
        showDate(null); // Update UI immediately
    }

    function buildRenderer(mesh, globe) {
        if (!mesh || !globe) return null;

        report.status("Rendering Globe...");
        log.time("rendering map");

        // UNDONE: better way to do the following?
        var dispatch = _.clone(Backbone.Events);
        if (rendererAgent._previous) {
            rendererAgent._previous.stopListening();
        }
        rendererAgent._previous = dispatch;

        // First clear map and foreground svg contents.
        µ.removeChildren(d3.select("#map").node());
        µ.removeChildren(d3.select("#foreground").node());
        // Create new map svg elements.
        globe.defineMap(d3.select("#map"), d3.select("#foreground"));

        var path = d3.geo.path().projection(globe.projection).pointRadius(7);

        // Add glow/outline sphere behind the map
        var globeOutline = d3.select("#map").select(".globe-outline");
        if (!globeOutline.node()) {
            globeOutline = d3.select("#map").insert("path", ":first-child")
                .attr("class", "globe-outline")
                .datum({ type: "Sphere" })
                .attr("d", path)
                .attr("fill", "#000000")
                .attr("stroke", "#000000")
                .attr("stroke-width", "2");
        }

        var coastline = d3.select(".coastline");
        var lakes = d3.select(".lakes");

        var sphereD = path({ type: "Sphere" });
        d3.select("#map").selectAll("path").attr("d", path);
        d3.selectAll(".background-sphere").attr("d", sphereD);
        d3.selectAll(".globe-outline").attr("d", sphereD);

        d3.select("#foreground").selectAll("path").attr("d", path);
        d3.selectAll(".foreground-sphere").attr("d", sphereD);  // do an initial draw -- fixes issue with safari

        function drawLocationMark(point, coord) {
            // Disable markers in background mode - REMOVED to restore small icon effects
            // if (d3.select("body").classed("background-mode")) return;

            // show the location on the map if defined
            // Relax dependency on fieldAgent to allow marking even if data is missing
            // var grid = gridAgent.value();
            // if (grid && !grid.primaryGrid.isInsideBoundary(point[0], point[1])) {
            //    return;
            // }
            if (coord && _.isFinite(coord[0]) && _.isFinite(coord[1])) {
                var mark = d3.select(".location-mark");
                if (!mark.node()) {
                    mark = d3.select("#foreground").append("path").attr("class", "location-mark");
                }
                mark.datum({ type: "Point", coordinates: coord }).attr("d", path);
            }
        }

        // Draw the location mark if one is currently visible.
        if (activeLocation.point && activeLocation.coord) {
            drawLocationMark(activeLocation.point, activeLocation.coord);
        }

        // Throttled draw method helps with slow devices that would get overwhelmed by too many redraw events.
        var REDRAW_WAIT = 5;  // milliseconds
        var doDraw_throttled = _.throttle(doDraw, REDRAW_WAIT, { leading: false });

        // Throttle data redraws to prevent overwhelming the field agent during rapid movement
        var triggerRedraw = _.throttle(function () {
            rendererAgent.trigger("redraw");
        }, 100);

        function doDraw() {
            // Explicitly update all key paths to ensure synchronization
            var path = d3.geo.path().projection(globe.projection).pointRadius(7);
            var sphereD = path({ type: "Sphere" });

            d3.select("#map").selectAll("path").attr("d", path);
            d3.selectAll(".background-sphere").attr("d", sphereD);
            d3.selectAll(".globe-outline").attr("d", sphereD);

            d3.select("#foreground").selectAll("path").attr("d", path);
            d3.selectAll(".foreground-sphere").attr("d", sphereD);

            triggerRedraw();
        }

        // Attach to map rendering events on input controller.
        dispatch.listenTo(
            inputController, {
            moveStart: function () {
                coastline.datum(mesh.coastLo);
                lakes.datum(mesh.lakesLo);
                rendererAgent.trigger("start");
                // Hide animation during interaction to avoid scale mismatch artifacts
                d3.select("#animation").style("opacity", 0);
                stopCurrentAnimation(true);
            },
            move: function () {
                doDraw_throttled();
            },
            moveEnd: function (options) {
                var isBackground = d3.select("body").classed("background-mode");

                // SYNC FIX: For auto-rotation, delay map drawing until animation starts to ensure synchronization
                if (isBackground && options && options.source === "autorotate") {
                    rendererAgent.trigger("render");
                    return;
                }

                // In background mode, keep using Lo-Res mesh to prevent lag during auto-rotation
                coastline.datum(isBackground ? mesh.coastLo : mesh.coastHi);
                lakes.datum(isBackground ? mesh.lakesLo : mesh.lakesHi);

                var p = d3.geo.path().projection(globe.projection).pointRadius(7);
                var sphereD = p({ type: "Sphere" });

                d3.select("#map").selectAll("path").attr("d", p);
                d3.selectAll(".background-sphere").attr("d", sphereD);
                d3.selectAll(".globe-outline").attr("d", sphereD);

                d3.select("#foreground").selectAll("path").attr("d", p);
                d3.selectAll(".foreground-sphere").attr("d", sphereD);

                // Auto-HD Logic (Plan B): Switch to 0.25 degree data when zoomed in
                if (!isBackground) {
                    var scale = globe.projection.scale();
                    var currentHd = configuration.get("hd");
                    // Threshold 1100 is approx 3x zoom (default scale ~300-400)
                    if (scale > 1100 && !currentHd) {
                        configuration.save({ hd: true });
                    } else if (scale < 1100 && currentHd) {
                        configuration.save({ hd: false });
                    }
                }

                rendererAgent.trigger("render");
            },
            click: drawLocationMark
        });

        // Finally, inject the globe model into the input controller. Do it on the next event turn to ensure
        // renderer is fully set up before events start flowing.
        when(true).then(function () {
            inputController.globe(globe);
        });

        log.timeEnd("rendering map");
        return "ready";
    }

    function createMask(globe) {
        if (!globe) return null;

        log.time("render mask");

        // Expand mask for background mode to prevent clipping when zoomed in
        var isBackground = d3.select("body").classed("background-mode");
        var BUFFER = isBackground ? 400 : 0; // Large buffer for background mode

        // Create a detached canvas, ask the model to define the mask polygon, then fill with an opaque color.
        var width = view.width + 2 * BUFFER, height = view.height + 2 * BUFFER;
        var canvas = d3.select(document.createElement("canvas")).attr("width", width).attr("height", height).node();
        var context = canvas.getContext("2d");

        // Translate context to center the view within the buffered canvas
        if (BUFFER > 0) {
            context.translate(BUFFER, BUFFER);
        }

        var globeContext = globe.defineMask(context);
        globeContext.fillStyle = "rgba(0, 0, 0, 1)";
        globeContext.fill();
        // Expand the mask slightly to prevent red edge artifacts
        globeContext.lineWidth = 6;
        globeContext.strokeStyle = "rgba(0, 0, 0, 1)";
        globeContext.stroke();
        // d3.select("#display").node().appendChild(canvas);  // make mask visible for debugging

        var imageData = globeContext.getImageData(0, 0, width, height);
        var data = imageData.data;  // layout: [r, g, b, a, r, g, b, a, ...]
        log.timeEnd("render mask");
        return {
            imageData: imageData,
            isVisible: function (x, y) {
                // Adjust screen coordinates to canvas coordinates
                var cx = x + BUFFER;
                var cy = y + BUFFER;
                if (cx < 0 || cx >= width || cy < 0 || cy >= height) {
                    return false;
                }
                var i = (cy * width + cx) * 4;
                return data[i + 3] > 0;  // non-zero alpha means pixel is visible
            },
            set: function (x, y, rgba) {
                var cx = x + BUFFER;
                var cy = y + BUFFER;
                if (cx < 0 || cx >= width || cy < 0 || cy >= height) return this;
                var i = (cy * width + cx) * 4;
                data[i] = rgba[0];
                data[i + 1] = rgba[1];
                data[i + 2] = rgba[2];
                data[i + 3] = rgba[3];
                return this;
            }
        };
    }

    function createField(columns, bounds, mask) {

        /**
         * @returns {Array} wind vector [u, v, magnitude] at the point (x, y), or [NaN, NaN, null] if wind
         *          is undefined at that point.
         */
        function field(x, y) {
            var column = columns[Math.round(x)];
            return column && column[Math.round(y)] || NULL_WIND_VECTOR;
        }

        /**
         * @returns {boolean} true if the field is valid at the point (x, y)
         */
        field.isDefined = function (x, y) {
            return field(x, y)[2] !== null;
        };

        /**
         * @returns {boolean} true if the point (x, y) lies inside the outer boundary of the vector field, even if
         *          the vector field has a hole (is undefined) at that point, such as at an island in a field of
         *          ocean currents.
         */
        field.isInsideBoundary = function (x, y) {
            return field(x, y) !== NULL_WIND_VECTOR;
        };

        // Frees the massive "columns" array for GC. Without this, the array is leaked (in Chrome) each time a new
        // field is interpolated because the field closure's context is leaked, for reasons that defy explanation.
        field.release = function () {
            columns = [];
        };

        field.randomize = function (o) {  // UNDONE: this method is terrible
            var x, y;
            var safetyNet = 0;
            do {
                x = Math.round(_.random(bounds.x, bounds.xMax));
                y = Math.round(_.random(bounds.y, bounds.yMax));
            } while (!field.isDefined(x, y) && safetyNet++ < 30);
            o.x = x;
            o.y = y;
            return o;
        };

        field.overlay = mask.imageData;

        return field;
    }

    /**
     * Calculate distortion of the wind vector caused by the shape of the projection at point (x, y). The wind
     * vector is modified in place and returned by this function.
     */
    function distort(projection, λ, φ, x, y, scale, wind) {
        var u = wind[0] * scale;
        var v = wind[1] * scale;
        var d = µ.distortion(projection, λ, φ, x, y);

        // Scale distortion vectors by u and v, then add.
        wind[0] = d[0] * u + d[2] * v;
        wind[1] = d[1] * u + d[3] * v;
        return wind;
    }

    function interpolateField(globe, grids) {
        if (!globe || !grids) return null;

        var mask = createMask(globe);
        var primaryGrid = grids.primaryGrid;
        var overlayGrid = grids.overlayGrid;

        log.time("interpolating field");
        var d = when.defer(), cancel = this.cancel;

        var projection = globe.projection;
        var bounds = globe.bounds(view);
        // How fast particles move on the screen (arbitrary value chosen for aesthetics).
        var velocityScale = bounds.height * primaryGrid.particles.velocityScale;

        // Expand bounds for background mode to match the mask buffer
        var isBackground = d3.select("body").classed("background-mode");
        if (isBackground) {
            var BUFFER = 400;
            bounds.x -= BUFFER;
            bounds.y -= BUFFER;
            bounds.xMax += BUFFER;
            bounds.yMax += BUFFER;
            bounds.width += 2 * BUFFER;
            bounds.height += 2 * BUFFER;
        }

        var columns = [];
        var point = [];
        var x = bounds.x;
        var interpolate = primaryGrid.interpolate;
        var overlayInterpolate = overlayGrid.interpolate;
        var hasDistinctOverlay = primaryGrid !== overlayGrid;
        var scale = overlayGrid.scale;

        // Optimize for background mode: use coarser grid
        var isBackground = d3.select("body").classed("background-mode");
        // Use STEP=3 for background to improve performance for faster rotation
        var STEP = isBackground ? 3 : 1;

        function interpolateColumn(x) {
            var column = [];
            for (var y = bounds.y; y <= bounds.yMax; y += STEP) {
                if (mask.isVisible(x, y)) {
                    point[0] = x; point[1] = y;
                    var coord = projection.invert(point);
                    var color = TRANSPARENT_BLACK;
                    var wind = null;
                    if (coord) {
                        var λ = coord[0], φ = coord[1];
                        if (isFinite(λ)) {
                            wind = interpolate(λ, φ);
                            var scalar = null;
                            if (wind) {
                                wind = distort(projection, λ, φ, x, y, velocityScale, wind);
                                scalar = wind[2];
                            }
                            if (hasDistinctOverlay) {
                                scalar = overlayInterpolate(λ, φ);
                            }
                            if (µ.isValue(scalar)) {
                                color = scale.gradient(scalar, OVERLAY_ALPHA);
                            }
                        }
                    }
                    var val = wind || HOLE_VECTOR;
                    // Fill the block
                    for (var i = 0; i < STEP; i++) {
                        column[y + i] = val;
                        for (var j = 0; j < STEP; j++) {
                            mask.set(x + j, y + i, color);
                        }
                    }
                }
            }
            // Fill columns block
            for (var i = 0; i < STEP; i++) {
                columns[x + i] = column;
            }
        }

        report.status("");

        (function batchInterpolate() {
            try {
                if (!cancel.requested) {
                    var start = Date.now();
                    while (x < bounds.xMax) {
                        interpolateColumn(x);
                        x += STEP;
                        if ((Date.now() - start) > MAX_TASK_TIME) {
                            // Interpolation is taking too long. Schedule the next batch for later and yield.
                            report.progress((x - bounds.x) / (bounds.xMax - bounds.x));
                            setTimeout(batchInterpolate, MIN_SLEEP_TIME);
                            return;
                        }
                    }
                }
                d.resolve(createField(columns, bounds, mask));
            }
            catch (e) {
                d.reject(e);
            }
            report.progress(1);  // 100% complete
            log.timeEnd("interpolating field");
        })();

        return d.promise;
    }

    function animate(globe, field, grids) {
        if (!globe || !field || !grids) return;

        // Restore animation visibility when new animation starts
        d3.select("#animation").style("opacity", 1);

        // SYNC FIX: Draw map here for background mode to ensure it matches the data field
        var isBackground = d3.select("body").classed("background-mode");
        if (isBackground) {
            var mesh = meshAgent.value();
            if (mesh) {
                var coastline = d3.select(".coastline");
                var lakes = d3.select(".lakes");

                coastline.datum(mesh.coastLo);
                lakes.datum(mesh.lakesLo);

                var path = d3.geo.path().projection(globe.projection).pointRadius(7);
                var sphereD = path({ type: "Sphere" });

                d3.select("#map").selectAll("path").attr("d", path);
                d3.selectAll(".background-sphere").attr("d", sphereD);
                d3.selectAll(".globe-outline").attr("d", sphereD);
                d3.select("#foreground").selectAll("path").attr("d", path);
                d3.selectAll(".foreground-sphere").attr("d", sphereD);
            }
        }

        var cancel = this.cancel;
        var bounds = globe.bounds(view);
        // maxIntensity is the velocity at which particle color intensity is maximum
        var colorStyles = µ.windIntensityColorScale(INTENSITY_SCALE_STEP, grids.primaryGrid.particles.maxIntensity);
        var buckets = colorStyles.map(function () { return []; });
        var particleCount = Math.round(bounds.width * PARTICLE_MULTIPLIER);
        if (d3.select("body").classed("background-mode")) {
            particleCount = Math.round(particleCount * 0.5); // Reduce particles by 50% in background
            if (particleCount > 10000) particleCount = 10000; // Hard cap for performance
        }
        if (µ.isMobile()) {
            particleCount *= PARTICLE_REDUCTION;
        }
        var fadeFillStyle = µ.isFF() ? "rgba(0, 0, 0, 0.95)" : "rgba(0, 0, 0, 0.97)";  // FF Mac alpha behaves oddly

        log.debug("particle count: " + particleCount);
        var particles = [];
        for (var i = 0; i < particleCount; i++) {
            particles.push(field.randomize({ age: _.random(0, MAX_PARTICLE_AGE) }));
        }

        function evolve() {
            buckets.forEach(function (bucket) { bucket.length = 0; });
            particles.forEach(function (particle) {
                if (particle.age > MAX_PARTICLE_AGE) {
                    field.randomize(particle).age = 0;
                }
                var x = particle.x;
                var y = particle.y;
                var v = field(x, y);  // vector at current position
                var m = v[2];
                if (m === null) {
                    particle.age = MAX_PARTICLE_AGE;  // particle has escaped the grid, never to return...
                }
                else {
                    var xt = x + v[0];
                    var yt = y + v[1];
                    if (field.isDefined(xt, yt)) {
                        // Path from (x,y) to (xt,yt) is visible, so add this particle to the appropriate draw bucket.
                        particle.xt = xt;
                        particle.yt = yt;
                        buckets[colorStyles.indexFor(m)].push(particle);
                    }
                    else {
                        // Particle isn't visible, but it still moves through the field.
                        particle.x = xt;
                        particle.y = yt;
                    }
                }
                particle.age += 1;
            });
        }

        var g = d3.select("#animation").node().getContext("2d");
        g.lineWidth = PARTICLE_LINE_WIDTH;
        g.fillStyle = fadeFillStyle;

        function draw() {
            // Fade existing particle trails.
            var prev = g.globalCompositeOperation;
            g.globalCompositeOperation = "destination-in";
            g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
            g.globalCompositeOperation = prev;

            // Draw new particle trails.
            buckets.forEach(function (bucket, i) {
                if (bucket.length > 0) {
                    g.beginPath();
                    g.strokeStyle = colorStyles[i];
                    bucket.forEach(function (particle) {
                        g.moveTo(particle.x, particle.y);
                        g.lineTo(particle.xt, particle.yt);
                        particle.x = particle.xt;
                        particle.y = particle.yt;
                    });
                    g.stroke();
                }
            });
        }

        var staticFrameCount = 0;
        var MAX_STATIC_FRAMES = 50;

        (function frame() {
            try {
                if (cancel.requested) {
                    field.release();
                    return;
                }

                // If static mode is enabled, run for a limited number of frames to populate the screen
                if (configuration.get("static")) {
                    if (staticFrameCount >= MAX_STATIC_FRAMES) {
                        return;
                    }
                    staticFrameCount++;
                }

                evolve();
                draw();
                setTimeout(frame, FRAME_RATE);
            }
            catch (e) {
                report.error(e);
            }
        })();
    }

    function drawGridPoints(ctx, grid, globe) {
        if (!grid || !globe || !configuration.get("showGridPoints")) return;
        // Disable grid points in background mode
        if (d3.select("body").classed("background-mode")) return;

        ctx.fillStyle = "rgba(255, 255, 255, 1)";
        // Use the clipping behavior of a projection stream to quickly draw visible points.
        var stream = globe.projection.stream({
            point: function (x, y) {
                ctx.fillRect(Math.round(x), Math.round(y), 1, 1);
            }
        });
        grid.forEachPoint(function (λ, φ, d) {
            if (µ.isValue(d)) {
                stream.point(λ, φ);
            }
        });
    }

    function drawOverlay(field, overlayType) {
        if (!field) return;

        var ctx = d3.select("#overlay").node().getContext("2d"), grid = (gridAgent.value() || {}).overlayGrid;

        µ.clearCanvas(d3.select("#overlay").node());
        µ.clearCanvas(d3.select("#scale").node());
        if (overlayType) {
            if (overlayType !== "off") {
                // Determine buffer based on background mode to align the overlay correctly
                var isBackground = d3.select("body").classed("background-mode");
                var BUFFER = isBackground ? 400 : 0;
                ctx.putImageData(field.overlay, -BUFFER, -BUFFER);
            }
            drawGridPoints(ctx, grid, globeAgent.value());
        }

        if (grid) {
            // Draw color bar for reference.
            var colorBar = d3.select("#scale"), scale = grid.scale, bounds = scale.bounds;
            var c = colorBar.node(), g = c.getContext("2d"), n = c.width - 1;
            for (var i = 0; i <= n; i++) {
                var rgb = scale.gradient(µ.spread(i / n, bounds[0], bounds[1]), 1);
                g.fillStyle = "rgb(" + rgb[0] + "," + rgb[1] + "," + rgb[2] + ")";
                g.fillRect(i, 0, 1, c.height);
            }

            // Show tooltip on hover.
            colorBar.on("mousemove", function () {
                var x = d3.mouse(this)[0];
                var pct = µ.clamp((Math.round(x) - 2) / (n - 2), 0, 1);
                var value = µ.spread(pct, bounds[0], bounds[1]);
                var elementId = grid.type === "wind" ? "#location-wind-units" : "#location-value-units";
                var units = createUnitToggle(elementId, grid).value();
                colorBar.attr("title", µ.formatScalar(value, units) + " " + units.label);
            });
        }
    }

    /**
     * Extract the date the grids are valid, or the current date if no grid is available.
     * UNDONE: if the grids hold unloaded products, then the date can be extracted from them.
     *         This function would simplify nicely.
     */
    function validityDate(grids) {
        // When the active layer is considered "current", use its time as now, otherwise use current time as
        // now (but rounded down to the nearest three-hour block).
        var THREE_HOURS = 3 * HOUR;
        var now = grids ? grids.primaryGrid.date.getTime() : Math.floor(Date.now() / THREE_HOURS) * THREE_HOURS;
        var parts = configuration.get("date").split("/");  // yyyy/mm/dd or "current"
        var hhmm = configuration.get("hour") || "0000";
        return parts.length > 1 ?
            Date.UTC(+parts[0], parts[1] - 1, +parts[2], +hhmm.substring(0, 2)) :
            parts[0] === "current" ? now : null;
    }

    /**
     * Display the grid's validity date in the menu. Allow toggling between local and UTC time.
     */
    function showDate(grids) {
        var date;
        if (grids) {
            // Use the date from the grid data (refTime)
            date = new Date(grids.primaryGrid.date);
        } else {
            // Fallback to configuration date if grids not loaded yet
            date = new Date(validityDate(grids));
        }

        var isLocal = d3.select("#data-date").classed("local");
        var formatted = isLocal ? µ.toLocalISO(date) : µ.toUTCISO(date);
        d3.select("#data-date").text(formatted + " " + (isLocal ? "当地时间" : "世界标准时间"));
        d3.select("#toggle-zone").text("⇄ " + (isLocal ? "世界标准时间" : "当地时间"));
    }

    /**
     * Display the grids' types in the menu.
     */
    function showGridDetails(grids) {
        showDate(grids);
        var description = "", center = "";
        if (grids) {
            var langCode = d3.select("body").attr("data-lang") || "en";
            var pd = grids.primaryGrid.description(langCode), od = grids.overlayGrid.description(langCode);
            description = od.name + od.qualifier;
            if (grids.primaryGrid !== grids.overlayGrid) {
                // Combine both grid descriptions together with a " + " if their qualifiers are the same.
                description = (pd.qualifier === od.qualifier ? pd.name : pd.name + pd.qualifier) + " + " + description;
            }
            center = grids.overlayGrid.source;
        }
        d3.select("#data-layer").text(description);
        d3.select("#data-center").text(center);
    }

    /**
     * Constructs a toggler for the specified product's units, storing the toggle state on the element having
     * the specified id. For example, given a product having units ["m/s", "mph"], the object returned by this
     * method sets the element's "data-index" attribute to 0 for m/s and 1 for mph. Calling value() returns the
     * currently active units object. Calling next() increments the index.
     */
    function createUnitToggle(id, product) {
        var units = product.units, size = units.length;
        var index = +(d3.select(id).attr("data-index") || 0) % size;
        return {
            value: function () {
                return units[index];
            },
            next: function () {
                d3.select(id).attr("data-index", index = ((index + 1) % size));
            }
        };
    }

    /**
     * Display the specified wind value. Allow toggling between the different types of wind units.
     */
    function showWindAtLocation(wind, product) {
        var unitToggle = createUnitToggle("#location-wind-units", product), units = unitToggle.value();
        d3.select("#location-wind").text(µ.formatVector(wind, units));
        d3.select("#location-wind-units").text(units.label).on("click", function () {
            unitToggle.next();
            showWindAtLocation(wind, product);
        });
    }

    /**
     * Display the specified overlay value. Allow toggling between the different types of supported units.
     */
    function showOverlayValueAtLocation(value, product) {
        var unitToggle = createUnitToggle("#location-value-units", product), units = unitToggle.value();
        d3.select("#location-value").text(µ.formatScalar(value, units));
        d3.select("#location-value-units").text(units.label).on("click", function () {
            unitToggle.next();
            showOverlayValueAtLocation(value, product);
        });
    }

    // Stores the point and coordinate of the currently visible location. This is used to update the location
    // details when the field changes.
    var activeLocation = {};

    /**
     * Display a local data callout at the given [x, y] point and its corresponding [lon, lat] coordinates.
     * The location may not be valid, in which case no callout is displayed. Display location data for both
     * the primary grid and overlay grid, performing interpolation when necessary.
     */
    function showLocationDetails(point, coord) {
        // Disable location details in background mode
        if (d3.select("body").classed("background-mode")) return;

        point = point || [];
        coord = coord || [];
        var grids = gridAgent.value(), field = fieldAgent.value(), λ = coord[0], φ = coord[1];
        if (field && !field.isInsideBoundary(point[0], point[1])) {
            return;
        }

        clearLocationDetails(false);  // clean the slate
        activeLocation = { point: point, coord: coord };  // remember where the current location is

        if (_.isFinite(λ) && _.isFinite(φ)) {
            d3.select("#location-coord").text(µ.formatCoordinates(λ, φ));
            d3.select("#location-close").classed("invisible", false);
        }

        if (field && field.isDefined(point[0], point[1]) && grids) {
            var wind = grids.primaryGrid.interpolate(λ, φ);
            if (µ.isValue(wind)) {
                showWindAtLocation(wind, grids.primaryGrid);
            }
            if (grids.overlayGrid !== grids.primaryGrid) {
                var value = grids.overlayGrid.interpolate(λ, φ);
                if (µ.isValue(value)) {
                    showOverlayValueAtLocation(value, grids.overlayGrid);
                }
            }
        }
    }

    function updateLocationDetails() {
        showLocationDetails(activeLocation.point, activeLocation.coord);
    }

    function clearLocationDetails(clearEverything) {
        d3.select("#location-coord").text("");
        d3.select("#location-close").classed("invisible", true);
        d3.select("#location-wind").text("");
        d3.select("#location-wind-units").text("");
        d3.select("#location-value").text("");
        d3.select("#location-value-units").text("");
        if (clearEverything) {
            activeLocation = {};
            d3.select(".location-mark").remove();
        }
    }

    function stopCurrentAnimation(alsoClearCanvas) {
        animatorAgent.cancel();
        if (alsoClearCanvas) {
            µ.clearCanvas(d3.select("#animation").node());
        }
    }

    /**
     * Registers a click event handler for the specified DOM element which modifies the configuration to have
     * the attributes represented by newAttr. An event listener is also registered for configuration change events,
     * so when a change occurs the button becomes highlighted (i.e., class ".highlighted" is assigned or removed) if
     * the configuration matches the attributes for this button. The set of attributes used for the matching is taken
     * from newAttr, unless a custom set of keys is provided.
     */
    function bindButtonToConfiguration(elementId, newAttr, keys) {
        keys = keys || _.keys(newAttr);
        d3.select(elementId).on("click", function () {
            if (d3.select(elementId).classed("disabled")) return;
            configuration.save(newAttr);
        });
        configuration.on("change", function (model) {
            var attr = model.attributes;
            d3.select(elementId).classed("highlighted", _.isEqual(_.pick(attr, keys), _.pick(newAttr, keys)));
        });
    }

    function reportSponsorClick(type) {
        if (ga) {
            ga("send", "event", "sponsor", type);
        }
    }

    /**
     * Registers all event handlers to bind components and page elements together. There must be a cleaner
     * way to accomplish this...
     */
    function init() {
        // Background Mode Logic
        var params = {};
        if (window.location.search) {
            var pairs = window.location.search.substring(1).split("&");
            for (var i = 0; i < pairs.length; i++) {
                var pair = pairs[i].split("=");
                params[decodeURIComponent(pair[0])] = decodeURIComponent(pair[1]);
            }
        }

        var isBackground = params.background === "true";
        if (isBackground) {
            d3.select("body").classed("background-mode", true);
            configuration.set("showGridPoints", false);
            // Hide UI elements but keep interactivity
            d3.selectAll("#menu, #sponsor, #status, #progress, #about, #details, .location-mark, #location-close").style("display", "none");

            // Enhance 3D effect with shadow/glow
            // Removed static box-shadow which created a fixed vignette looking like a non-scaling outline
            // d3.select("#display").style("box-shadow", "inset 0 0 100px rgba(0,0,0,0.9)");

            // Add styles for the globe outline glow
            var style = document.createElement("style");
            style.innerHTML = `
                .globe-outline {
                    fill: #1a1a1a;
                    stroke: #333;
                    stroke-width: 1px;
                    filter: drop-shadow(0 0 15px rgba(64,158,255,0.6)) drop-shadow(0 0 50px rgba(64,158,255,0.3));
                }
                body.background-mode .location-mark {
                    display: none !important;
                }
            `;
            document.head.appendChild(style);

            // Auto-rotation logic
            var rotationSpeed = 0.3; // Increased speed
            var lastTime = Date.now();
            var isDragging = false;
            var lastInteractionTime = 0;

            // Pass mouse events to parent for background interaction (吸附 effect)
            window.addEventListener("mousemove", function (e) {
                // Only send if in background mode
                if (isBackground) {
                    parent.postMessage({
                        type: "mousemove",
                        x: e.clientX,
                        y: e.clientY
                    }, "*");
                }
            });

            // Listen for drag events to pause rotation using inputController for better reliability
            inputController.on("moveStart", function () {
                isDragging = true;
                lastInteractionTime = Date.now();
            });
            inputController.on("move", function () {
                lastInteractionTime = Date.now();
            });
            inputController.on("moveEnd", function () { isDragging = false; });

            d3.timer(function () {
                var now = Date.now();
                // Safety check: if stuck in dragging state for too long (e.g. mouseup missed), release it
                if (isDragging && now - lastInteractionTime > 1000) {
                    isDragging = false;
                }
                if (isDragging) return;
                // Update rotation every 100ms for smoothness and performance balance
                if (now - lastTime > 100) {
                    var o = configuration.get("orientation");
                    // If orientation is missing, set a default
                    if (!o) {
                        var globe = globeAgent.value();
                        if (!globe || !globe.projection) {
                            return false;
                        }
                        var rotate = globe.projection.rotate();
                        var scale = Math.round(globe.projection.scale());
                        o = [(-rotate[0]).toFixed(2), (-rotate[1]).toFixed(2), scale].join(",");
                        configuration.set({ orientation: o }, { silent: true });
                    }
                    if (o) {
                        var parts = o.split(",");
                        var lambda = +parts[0];
                        var phi = +parts[1];
                        var scale = +parts[2];

                        // Rotate longitude (East to West or West to East)
                        // Increasing lambda moves map to the left (Earth rotates East)
                        lambda = (lambda + rotationSpeed) % 360;

                        // Use .set() instead of .save() to avoid flooding the URL hash/history
                        // The source "autorotate" is handled in reorient() to trigger a lighter update
                        configuration.set({ orientation: [lambda.toFixed(2), phi, scale].join(",") }, { source: "autorotate" });
                    }
                    lastTime = now;
                }
                return false; // Keep timer running
            });
        }

        report.status("Initializing...");

        d3.select("#sponsor-link")
            .attr("target", µ.isEmbeddedInIFrame() ? "_new" : null)
            .on("click", reportSponsorClick.bind(null, "click"))
            .on("contextmenu", reportSponsorClick.bind(null, "right-click"))
        d3.select("#sponsor-hide").on("click", function () {
            d3.select("#sponsor").classed("invisible", true);
        });

        d3.selectAll(".fill-screen").attr("width", view.width).attr("height", view.height);
        // Adjust size of the scale canvas to fill the width of the menu to the right of the label.
        var label = d3.select("#scale-label").node();
        d3.select("#scale")
            .attr("width", (d3.select("#menu").node().offsetWidth - label.offsetWidth) * 0.9)
            .attr("height", 10);


        // Removed manual animation handlers to use bindButtonToConfiguration instead

        d3.select("#refresh-data").on("click", function () {
            console.log("点击更新数据按钮");
            var btn = d3.select(this);
            var originalText = btn.text();
            btn.text("更新中...").style("opacity", "0.5").style("pointer-events", "none");
            report.status("正在从 NOAA 获取最新数据...");

            d3.json("/api/weather/update", function (error, result) {
                console.log("更新结果:", error, result);
                btn.text(originalText).style("opacity", "1").style("pointer-events", "all");
                if (error || !result.success) {
                    var msg = "更新失败: " + (error ? error.statusText : result.message);
                    report.status(msg);
                    alert(msg); // 明确提示用户
                    return;
                }
                report.status("数据更新成功，正在重载...");
                // 强制刷新配置中的日期以触发重绘
                configuration.save({ date: "current", _force: Date.now() });
                stopCurrentAnimation(true);
                // 可以在这里重新加载整个页面，或者触发 gridAgent 重新获取数据
                // location.reload(); // Removed to prevent full page reload

                // Trigger grid rebuild
                gridAgent.submit(buildGrids);
            });
        });

        function updateScale() {
            var label = d3.select("#scale-label").node();
            var menu = d3.select("#menu").node();
            var menuWidth = menu.offsetWidth || 300; // Fallback width if menu is hidden
            var labelWidth = label.offsetWidth || 60; // Fallback width if label is hidden

            d3.select("#scale")
                .attr("width", (menuWidth - labelWidth) * 0.9) // Increased width ratio
                .attr("height", 14); // Match CSS height

            // Redraw overlay if needed
            var field = fieldAgent.value();
            if (field) {
                overlayAgent.submit(drawOverlay, field, configuration.get("overlayType"));
            }
        }

        d3.select("#menu-toggle").on("click", function () {
            var menu = d3.select("#menu");
            var isVisible = !menu.classed("invisible");
            menu.classed("invisible", isVisible);
            if (isVisible) {
                // Wait for transition
                setTimeout(updateScale, 300);
            }
        });

        // Date Picker Logic
        var datePicker = function () {
            var container = d3.select("#date-picker-container");
            var selectedDate = new Date();
            var selectedHour = "0000";

            function updateDays(year, month) {
                var firstDay = new Date(Date.UTC(year, month, 1)).getUTCDay();
                var daysInMonth = new Date(Date.UTC(year, month + 1, 0)).getUTCDate();
                var tbody = d3.select("#day-bunch");
                tbody.selectAll("*").remove();

                var date = 1;
                for (var i = 0; i < 6; i++) {
                    var tr = tbody.append("tr").attr("class", "week");
                    for (var j = 0; j < 7; j++) {
                        var td = tr.append("td");
                        if (i === 0 && j < firstDay) {
                            td.append("button").attr("class", "cloaked").text("00");
                        } else if (date > daysInMonth) {
                            td.append("button").attr("class", "cloaked").text("00");
                        } else {
                            var btn = td.append("button")
                                .attr("data-name", date)
                                .text(date < 10 ? "0" + date : date)
                                .attr("aria-selected", date === selectedDate.getUTCDate())
                                .on("click", function () {
                                    var d = +d3.select(this).attr("data-name");
                                    selectedDate.setUTCDate(d);
                                    tbody.selectAll("button").attr("aria-selected", false);
                                    d3.select(this).attr("aria-selected", true);
                                });
                            date++;
                        }
                    }
                    if (date > daysInMonth) break;
                }
            }

            function populate() {
                var yearBunch = d3.select("#year-bunch");
                yearBunch.selectAll("*").remove();
                var currentYear = new Date().getUTCFullYear();
                for (var y = currentYear - 5; y <= currentYear + 1; y++) {
                    yearBunch.append("button")
                        .text(y)
                        .attr("aria-selected", y === selectedDate.getUTCFullYear())
                        .on("click", function () {
                            var y = +d3.select(this).text();
                            selectedDate.setUTCFullYear(y);
                            yearBunch.selectAll("button").attr("aria-selected", false);
                            d3.select(this).attr("aria-selected", true);
                            updateDays(selectedDate.getUTCFullYear(), selectedDate.getUTCMonth());
                        });
                }

                var monthBunch = d3.select("#month-bunch");
                monthBunch.selectAll("*").remove();
                for (var m = 0; m < 12; m++) {
                    monthBunch.append("button")
                        .text((m + 1) < 10 ? "0" + (m + 1) : (m + 1))
                        .attr("aria-selected", m === selectedDate.getUTCMonth())
                        .on("click", function () {
                            var m = +d3.select(this).text() - 1;
                            selectedDate.setUTCMonth(m);
                            monthBunch.selectAll("button").attr("aria-selected", false);
                            d3.select(this).attr("aria-selected", true);
                            updateDays(selectedDate.getUTCFullYear(), selectedDate.getUTCMonth());
                        });
                }

                var hourBunch = d3.select("#hour-bunch");
                hourBunch.selectAll("*").remove();
                var hours = ["00", "06", "12", "18"];
                for (var i = 0; i < hours.length; i++) {
                    var h = hours[i];
                    hourBunch.append("button")
                        .text(h)
                        .attr("aria-selected", h + "00" === selectedHour)
                        .on("click", function () {
                            var h = d3.select(this).text();
                            selectedHour = h + "00";
                            hourBunch.selectAll("button").attr("aria-selected", false);
                            d3.select(this).attr("aria-selected", true);
                        });
                }

                updateDays(selectedDate.getUTCFullYear(), selectedDate.getUTCMonth());
            }

            return {
                show: function () {
                    var attr = configuration.attributes;
                    var d;
                    if (attr.date === "current") {
                        d = new Date();
                        // Default to the closest previous cycle (00, 06, 12, 18)
                        var h = d.getUTCHours();
                        var cycle = Math.floor(h / 6) * 6;
                        selectedHour = (cycle < 10 ? "0" : "") + cycle + "00";
                    } else {
                        var parts = attr.date.split("/");
                        d = new Date(Date.UTC(+parts[0], parts[1] - 1, +parts[2]));
                        selectedHour = attr.hour || "0000";
                    }
                    selectedDate = d;
                    populate();
                    container.classed("invisible", false);
                },
                hide: function () {
                    container.classed("invisible", true);
                },
                apply: function () {
                    var dateStr = [
                        selectedDate.getUTCFullYear(),
                        µ.zeroPad(selectedDate.getUTCMonth() + 1, 2),
                        µ.zeroPad(selectedDate.getUTCDate(), 2)
                    ].join("/");
                    configuration.save({ date: dateStr, hour: selectedHour });
                    this.hide();
                }
            };
        }();

        d3.select("#show-calendar").on("click", function () {
            try {
                console.log("Attempting to open date picker...");
                datePicker.show();
            } catch (e) {
                console.error("Failed to open date picker:", e);
                report.error("Date picker error: " + e.message);
                alert("无法打开日期选择器，请刷新页面重试。");
            }
        });

        d3.select("#date-picker-close").on("click", function () { datePicker.hide(); });
        d3.select("#date-picker-cancel").on("click", function () { datePicker.hide(); });
        d3.select("#date-picker-ok").on("click", function () { datePicker.apply(); });

        d3.select("#toggle-zone").on("click", function () {
            // 这里可能需要触发 Backbone View 的事件
            // 简单处理：如果当前是“当地时间”，则切换逻辑在内部处理
        });

        d3.select("#toggle-utc").on("click", function () {
            // 专门处理切换到 UTC 的逻辑
        });

        d3.select("#earth-link").on("click", function () {
            window.open("http://earth.nullschool.net/" + window.location.hash, "_blank");
        });

        if (µ.isFF()) {
            // Workaround FF performance issue of slow click behavior on map having thick coastlines.
            d3.select("#display").classed("firefox", true);
        }

        // Tweak document to distinguish CSS styling between touch and non-touch environments. Hacky hack.
        if ("ontouchstart" in document.documentElement) {
            d3.select(document).on("touchstart", function () { });  // this hack enables :active pseudoclass
        }
        else {
            d3.select(document.documentElement).classed("no-touch", true);  // to filter styles problematic for touch
        }

        // Bind configuration to URL bar changes.
        d3.select(window).on("hashchange", function () {
            log.debug("hashchange");
            configuration.fetch({ trigger: "hashchange" });
        });

        configuration.on("change", report.reset);

        configuration.on("change:hd", function (model, value) {
            d3.select("#option-hd").classed("highlighted", value);
        });

        meshAgent.listenTo(configuration, "change:topology", function (context, attr) {
            meshAgent.submit(buildMesh, attr);
        });

        globeAgent.listenTo(configuration, "change:projection", function (source, attr) {
            globeAgent.submit(buildGlobe, attr);
        });

        var debouncedBuildGrids = _.debounce(function () {
            gridAgent.submit(buildGrids);
        }, isBackground ? 200 : 1500);

        gridAgent.listenTo(configuration, "change", function () {
            var changed = _.keys(configuration.changedAttributes()), rebuildRequired = false;

            // Build a new grid if any layer-related attributes have changed.
            if (_.intersection(changed, ["date", "hour", "param", "surface", "level", "hd", "_force"]).length > 0) {
                rebuildRequired = true;
            }
            // In HD mode, if orientation or projection changes, we need to rebuild (fetch new slice)
            if (configuration.get("hd") && _.intersection(changed, ["orientation", "projection"]).length > 0) {
                rebuildRequired = true;
            }

            // Build a new grid if the new overlay type is different from the current one.
            var overlayType = configuration.get("overlayType") || "default";
            if (_.indexOf(changed, "overlayType") >= 0 && overlayType !== "off") {
                var grids = (gridAgent.value() || {}), primary = grids.primaryGrid, overlay = grids.overlayGrid;
                if (!overlay) {
                    // Do a rebuild if we have no overlay grid.
                    rebuildRequired = true;
                }
                else if (overlay.type !== overlayType && !(overlayType === "default" && primary === overlay)) {
                    // Do a rebuild if the types are different.
                    rebuildRequired = true;
                }
            }

            if (rebuildRequired) {
                showDate(null); // Update UI immediately
                debouncedBuildGrids();
            }
        });
        gridAgent.on("submit", function () {
            showGridDetails(null);
        });
        gridAgent.on("update", function (grids) {
            showGridDetails(grids);
        });
        d3.select("#toggle-zone").on("click", function () {
            d3.select("#data-date").classed("local", !d3.select("#data-date").classed("local"));
            showDate(gridAgent.cancel.requested ? null : gridAgent.value());
        });

        function startRendering() {
            rendererAgent.submit(buildRenderer, meshAgent.value(), globeAgent.value());
        }
        rendererAgent.listenTo(meshAgent, "update", startRendering);
        rendererAgent.listenTo(globeAgent, "update", startRendering);

        function startInterpolation() {
            fieldAgent.submit(interpolateField, globeAgent.value(), gridAgent.value());
        }
        function cancelInterpolation() {
            fieldAgent.cancel();
        }
        function clearCanvases() {
            stopCurrentAnimation(true);
            µ.clearCanvas(d3.select("#overlay").node());
        }

        fieldAgent.listenTo(gridAgent, "update", startInterpolation);
        fieldAgent.listenTo(rendererAgent, "render", startInterpolation);
        fieldAgent.listenTo(rendererAgent, "start", function () {
            cancelInterpolation();
            clearCanvases();
        });
        fieldAgent.listenTo(rendererAgent, "redraw", function () {
            if (d3.select("body").classed("background-mode")) {
                startInterpolation();
            } else {
                cancelInterpolation();
                clearCanvases();
            }
        });

        animatorAgent.listenTo(fieldAgent, "update", function (field) {
            if (configuration.get("static")) {
                // If static mode is enabled, clear the animation canvas to prevent ghosting
                // and do not restart the animation loop.
                µ.clearCanvas(d3.select("#animation").node());
                return;
            }
            animatorAgent.submit(animate, globeAgent.value(), field, gridAgent.value());
        });
        animatorAgent.listenTo(rendererAgent, "start", function () {
            if (!d3.select("body").classed("background-mode")) {
                stopCurrentAnimation(true);
            }
        });
        animatorAgent.listenTo(gridAgent, "submit", stopCurrentAnimation.bind(null, false));
        // In background mode, don't stop animation when field is interpolating to prevent freezing
        animatorAgent.listenTo(fieldAgent, "submit", function () {
            if (!d3.select("body").classed("background-mode")) {
                stopCurrentAnimation(false);
            }
        });

        overlayAgent.listenTo(fieldAgent, "update", function () {
            updateScale();
            overlayAgent.submit(drawOverlay, fieldAgent.value(), configuration.get("overlayType"));
        });
        overlayAgent.listenTo(rendererAgent, "start", function () {
            updateScale();
            overlayAgent.submit(drawOverlay, fieldAgent.value(), null);
        });
        overlayAgent.listenTo(configuration, "change", function () {
            var changed = _.keys(configuration.changedAttributes())
            // if only overlay relevant flags have changed...
            if (_.intersection(changed, ["overlayType", "showGridPoints"]).length > 0) {
                updateScale();
                overlayAgent.submit(drawOverlay, fieldAgent.value(), configuration.get("overlayType"));
            }
        });

        // Add event handlers for showing, updating, and removing location details.
        inputController.on("click", showLocationDetails);
        fieldAgent.on("update", updateLocationDetails);
        d3.select("#location-close").on("click", _.partial(clearLocationDetails, true));

        // Modify menu depending on what mode we're in.
        configuration.on("change:param", function (context, mode) {
            d3.selectAll(".ocean-mode").classed("invisible", mode !== "ocean");
            d3.selectAll(".wind-mode").classed("invisible", mode !== "wind");
            d3.selectAll(".chem-mode").classed("invisible", mode !== "chem");
            d3.selectAll(".particulates-mode").classed("invisible", mode !== "particulates");
            d3.selectAll(".cloud-mode").classed("invisible", mode !== "cloud");
            d3.selectAll(".profile-mode").classed("invisible", mode !== "profile");
            d3.selectAll(".surface-mode").classed("invisible", mode !== "surface");
            d3.selectAll(".level-mode").classed("invisible", !_.contains(["wind", "cloud", "profile"], mode));
            switch (mode) {
                case "wind":
                case "chem":
                case "particulates":
                case "cloud":
                case "profile":
                case "surface":
                    d3.select("#nav-backward-more").attr("title", "-1 Day");
                    d3.select("#nav-backward").attr("title", "-6 Hours");
                    d3.select("#nav-forward").attr("title", "+6 Hours");
                    d3.select("#nav-forward-more").attr("title", "+1 Day");
                    break;
                case "ocean":
                    d3.select("#nav-backward-more").attr("title", "-1 Month");
                    d3.select("#nav-backward").attr("title", "-5 Days");
                    d3.select("#nav-forward").attr("title", "+5 Days");
                    d3.select("#nav-forward-more").attr("title", "+1 Month");
                    break;
            }
        });

        // Add handlers for mode buttons.
        d3.select("#wind-mode-enable").on("click", function () {
            if (configuration.get("param") !== "wind") {
                configuration.save({ param: "wind", surface: "surface", level: "level", overlayType: "default" });
            }
        });
        configuration.on("change:param", function (x, param) {
            d3.select("#wind-mode-enable").classed("highlighted", param === "wind");
        });
        d3.select("#chem-mode-enable").on("click", function () {
            if (configuration.get("param") !== "chem") {
                configuration.save({ param: "chem", surface: "surface", level: "level", overlayType: "total_ozone" });
            }
        });
        configuration.on("change:param", function (x, param) {
            d3.select("#chem-mode-enable").classed("highlighted", param === "chem");
        });
        d3.select("#ocean-mode-enable").on("click", function () {
            if (configuration.get("param") !== "ocean") {
                // When switching between modes, there may be no associated data for the current date. So we need
                // find the closest available according to the catalog. This is not necessary if date is "current".
                // UNDONE: this code is annoying. should be easier to get date for closest ocean product.
                var ocean = { param: "ocean", surface: "surface", level: "currents", overlayType: "default" };
                var attr = _.clone(configuration.attributes);
                if (attr.date === "current") {
                    configuration.save(ocean);
                }
                else {
                    when.all(products.productsFor(_.extend(attr, ocean))).spread(function (product) {
                        if (product.date) {
                            configuration.save(_.extend(ocean, µ.dateToConfig(product.date)));
                        }
                    }).otherwise(report.error);
                }
                stopCurrentAnimation(true);  // cleanup particle artifacts over continents
            }
        });
        configuration.on("change:param", function (x, param) {
            d3.select("#ocean-mode-enable").classed("highlighted", param === "ocean");
        });
        d3.select("#particulates-mode-enable").on("click", function () {
            if (configuration.get("param") !== "particulates") {
                configuration.save({ param: "particulates", surface: "surface", level: "level", overlayType: "default" });
            }
        });
        configuration.on("change:param", function (x, param) {
            d3.select("#particulates-mode-enable").classed("highlighted", param === "particulates");
        });
        d3.select("#cloud-mode-enable").on("click", function () {
            if (configuration.get("param") !== "cloud") {
                configuration.save({ param: "cloud", surface: "surface", level: "level", overlayType: "cloud_water" });
            }
        });
        configuration.on("change:param", function (x, param) {
            d3.select("#cloud-mode-enable").classed("highlighted", param === "cloud");
        });
        d3.select("#profile-mode-enable").on("click", function () {
            if (configuration.get("param") !== "profile") {
                configuration.save({ param: "profile", surface: "surface", level: "level", overlayType: "vertical_velocity" });
            }
        });
        configuration.on("change:param", function (x, param) {
            d3.select("#profile-mode-enable").classed("highlighted", param === "profile");
        });
        d3.select("#surface-mode-enable").on("click", function () {
            if (configuration.get("param") !== "surface") {
                configuration.save({ param: "surface", surface: "surface", level: "level", overlayType: "soil_temp" });
            }
        });
        configuration.on("change:param", function (x, param) {
            d3.select("#surface-mode-enable").classed("highlighted", param === "surface");
        });

        // Add logic to disable buttons that are incompatible with each other.
        configuration.on("change:overlayType", function (x, ot) {
            // Removed restriction for surface level
        });
        configuration.on("change:surface", function (x, s) {
            // Removed restriction for air density and wind power density
        });

        // Add event handlers for the time navigation buttons.
        d3.select("#nav-backward-more").on("click", navigate.bind(null, -10));
        d3.select("#nav-forward-more").on("click", navigate.bind(null, +10));
        d3.select("#nav-backward").on("click", navigate.bind(null, -1));
        d3.select("#nav-forward").on("click", navigate.bind(null, +1));
        d3.select("#nav-now").on("click", function () {
            var d = new Date();
            var h = d.getUTCHours();
            var cycle = Math.floor(h / 6) * 6;
            var hourStr = (cycle < 10 ? "0" : "") + cycle + "00";
            var dateStr = [
                d.getUTCFullYear(),
                µ.zeroPad(d.getUTCMonth() + 1, 2),
                µ.zeroPad(d.getUTCDate(), 2)
            ].join("/");
            configuration.save({ date: dateStr, hour: hourStr });
        });

        d3.select("#option-show-grid").on("click", function () {
            configuration.save({ showGridPoints: !configuration.get("showGridPoints") });
        });
        configuration.on("change:showGridPoints", function (x, showGridPoints) {
            d3.select("#option-show-grid").classed("highlighted", showGridPoints);
        });

        d3.select("#option-hd").on("click", function () {
            configuration.save({ hd: !configuration.get("hd") });
        });
        configuration.on("change:hd", function (x, hd) {
            d3.select("#option-hd").classed("highlighted", hd);
        });

        d3.select("#option-static").on("click", function () {
            configuration.save({ static: !configuration.get("static") });
        });
        configuration.on("change:static", function (x, val) {
            var btn = d3.select("#option-static");
            btn.classed("highlighted", val);
            btn.text(val ? "动态" : "静态"); // Toggle label: if static is on (val=true), show "Dynamic" (next action), else "Static"
            btn.attr("title", val ? "点击切换为动态模式" : "点击切换为静态模式");
            if (val) {
                stopCurrentAnimation(false);
            } else {
                animatorAgent.submit(animate, globeAgent.value(), fieldAgent.value(), gridAgent.value());
            }
        });

        // Add handlers for all wind level buttons.
        d3.selectAll(".surface").each(function () {
            var id = this.id, parts = id.split("-");
            bindButtonToConfiguration("#" + id, { param: "wind", surface: parts[0], level: parts[1] });
        });

        // Add handlers for all overlay buttons.
        products.overlayTypes.forEach(function (type) {
            bindButtonToConfiguration("#overlay-" + type, { overlayType: type });
        });
        bindButtonToConfiguration("#overlay-wind", { param: "wind", overlayType: "default" });
        bindButtonToConfiguration("#overlay-ocean-off", { overlayType: "off" });
        bindButtonToConfiguration("#overlay-currents", { overlayType: "default" });
        bindButtonToConfiguration("#overlay-chem-off", { overlayType: "off" });
        bindButtonToConfiguration("#overlay-cloud-off", { overlayType: "off" });
        bindButtonToConfiguration("#overlay-profile-off", { overlayType: "off" });
        bindButtonToConfiguration("#overlay-surface-off", { overlayType: "off" });
        bindButtonToConfiguration("#overlay-particulates-off", { overlayType: "off" });
        bindButtonToConfiguration("#overlay-total_ozone", { param: "chem", overlayType: "total_ozone" });
        bindButtonToConfiguration("#overlay-pm2_5", { param: "particulates", overlayType: "pm2_5" });

        // Add handlers for all projection buttons.
        globes.keys().forEach(function (p) {
            bindButtonToConfiguration("#" + p, { projection: p, orientation: "" }, ["projection"]);
        });

        // When touch device changes between portrait and landscape, rebuild globe using the new view size.
        d3.select(window).on("orientationchange", function () {
            view = µ.view();
            globeAgent.submit(buildGlobe, configuration.get("projection"));
        });

        // Handle window resize
        window.addEventListener("resize", _.debounce(function () {
            view = µ.view();
            d3.selectAll(".fill-screen").attr("width", view.width).attr("height", view.height);

            // Adjust size of the scale canvas
            var label = d3.select("#scale-label").node();
            if (label) {
                d3.select("#scale")
                    .attr("width", (d3.select("#menu").node().offsetWidth - label.offsetWidth) * 0.9)
                    .attr("height", 10);
            }

            globeAgent.submit(buildGlobe, configuration.get("projection"));
        }, 300));
    }

    function start() {
        // Everything is now set up, so load configuration from the hash fragment and kick off change events.
        configuration.fetch();
    }

    when(true).then(init).then(start).otherwise(report.error);

})();
