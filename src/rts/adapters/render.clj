(ns rts.adapters.render
  (:require [clojure.string :as string]
            [quil.core :as q]
            [quil.middleware :as m]
            [rts.adapters.animation :refer [unit-animations]]
            [rts.adapters.inspector :refer [start-inspector update-inspector]]
            [rts.application.commands :refer [handle]]
            [rts.domain.grid :refer [coords in-bounds? terrain-at]]
            [rts.domain.state :refer [tile-info]]
            [rts.domain.time :refer [day-of season-of season-progress
                                     ticks-per-season ticks-per-year]]
            [rts.domain.world :refer [initial-state]]))

(def tile-size 24)
(def status-bar-height 20)
(def frames-per-tick 30)
(def rejected-move-frames 20)
(def ellipse-size 8)
(def max-fruit 20)

(def palette {:grass {:spring [120 200 80]
                      :summer [90 160 60]
                      :autumn [180 150 80]
                      :winter [200 205 190]}
              :forest {:spring [70 140 70]
                       :summer [40 100 45]
                       :autumn [160 80 35]
                       :winter [85 70 60]}
              :water {:spring [70 140 200]
                      :summer [40 110 180]
                      :autumn [90 110 140]
                      :winter [170 200 225]}})

(defn blend [values1 values2 ratio]
  (mapv (fn [a b] (+ a (* ratio (- b a)))) values1 values2))

(defn fade [color1 color2 frames-remaining fade-size]
  (let [ratio (/ frames-remaining fade-size)]
    (blend color1 color2  ratio)))

(defn terrain-color [terrain tick]
  (let [half-season-ago (mod (- tick (quot ticks-per-season 2)) ticks-per-year)
        season (season-of half-season-ago)
        next-season (season-of (+ ticks-per-season half-season-ago))
        terrain-set (terrain palette)]
    (blend (season terrain-set)
           (next-season terrain-set)
           (season-progress half-season-ago))))

(defn fruit-count [amount capacity]
  (-> (/ amount capacity)
      (* max-fruit)
      double
      Math/ceil
      int))

(defn fruit-slots [position]
  (let [rnd  (java.util.Random. (hash position))]
    (->>  (repeatedly (* 2 max-fruit) #(.nextInt rnd tile-size))
          (partition 2)
          (mapv vec))))

(defn format-number [n]
  (cond
    (not n)               "0"
    (== n (Math/floor n)) (str (int n))
    :else                 (-> n (* 10) Math/round (/ 10.0))))

(defn status-text [state ui-state]
  (let [{:keys [resources]} state
        tick (get-in state [:time :tick] 0)
        food (-> resources :food format-number)]
    (str "food: " food " | day " (inc (day-of tick)) ", " (name (season-of tick))
         (when (:paused? ui-state) " [PAUSED]"))))

(defn deposit-text [[kind {amount :amount capacity :capacity}]]
  (str (format-number amount) "/" capacity " " (name kind)))

(defn tile-info-text [info]
  (str (name (:terrain info))
       (when (seq (:deposits info))
         (format " (%s)" (string/join ", " (map deposit-text (:deposits info)))))))

(defn hover-text [game-state ui-state]
  (when-let [hovered-tile (get ui-state :hovered)]
    (tile-info-text (tile-info game-state hovered-tile))))

(defn pixel->tile [[x y]]
  [(quot x tile-size) (quot y tile-size)])
(defn tile->pixel [[x y]]
  [(* x tile-size) (* y tile-size)])

(defn tile-center [x]
  (+ (* x tile-size) (/ tile-size 2)))

(defn display-position [unit animation progress]
  (if (nil? animation)
    (:position unit)
    (let [{:keys [from to]} animation]
      (blend from to progress))))

(defn displayed-unit-position
  "This function returns the actual display position of the given unit given the animations stored in the ui state"
  [unit app-state]
  (let [{:keys [frames-since-tick animations]} (:ui app-state)]
    (display-position
     unit
     (get animations (:id unit))
     (/ frames-since-tick frames-per-tick))))

(defn unit-at-pixel [pixel app-state]
  (let [[x y] pixel
        units (get-in app-state [:game :units])
        [_ unit] (first (filter (fn [[_ unit]]
                                  (let [[tx ty] (tile->pixel (displayed-unit-position unit app-state))]
                                    (and (>= x tx) (< x (+ tx tile-size))
                                         (>= y ty) (< y (+ ty tile-size)))))  units))]
    unit))

(defn draw-bar [app-state]
  (let [ui-state (:ui app-state)
        game-state (:game app-state)
        {:keys [width height]} (:grid game-state)
        row (+ 15 (* height tile-size))
        status (status-text game-state ui-state)
        hover (hover-text game-state ui-state)
        col1 10]
    (q/fill 0)
    (q/rect 0 (* height tile-size) (* width tile-size) status-bar-height)
    (q/fill 255)
    (q/text status col1 row)
    (when hover (q/text hover (- (* width tile-size) (+ col1 (q/text-width hover))) row))))

(defn draw-on-tile [draw-fn x y]
  (draw-fn (* x tile-size) (* y tile-size) tile-size tile-size))

(defn draw-path [unit selected? display-position]
  (let [[x y] display-position]
    (when (and selected? (seq (:path unit)))
      (doseq [[[x1 y1] [x2 y2]] (partition 2 1 (cons [x y] (:path unit)))]
        (q/stroke 125 125 125)
        (q/stroke-weight 2)
        (q/line  (tile-center x1) (tile-center y1)
                 (tile-center x2) (tile-center y2)))
      (let [[xn yn] (last (:path unit))]
        (q/stroke 0 255 0)
        (q/stroke-weight 2)
        (q/ellipse-mode :center)
        (q/ellipse (tile-center xn)
                   (tile-center yn)
                   ellipse-size ellipse-size)
        (q/ellipse-mode :corner))
      (q/no-stroke))))

(defn draw-rejected-move [{:keys [tile frames-remaining]}]
  (let [[xn yn] tile
        [r g b a] (fade [255 0 0 0] [255 0 0 255] frames-remaining rejected-move-frames)]
    (q/stroke r g b a)
    (q/no-fill)
    (q/stroke-weight 2)
    (q/ellipse-mode :center)
    (q/ellipse (tile-center xn) (tile-center yn) ellipse-size ellipse-size)
    (q/ellipse-mode :corner)
    (q/no-stroke)))

(defn draw-unit [unit app-state]
  (let [[x y] (displayed-unit-position unit app-state)
        selected? (= (:id unit) (get-in app-state [:ui :selected]))]
    (draw-path unit selected? [x y])
    (q/fill 189 88 184)
    (draw-on-tile q/ellipse x y)
    (when selected?
      (q/no-fill)
      (q/stroke 255 255 0)              ; yellow outline
      (q/stroke-weight 2)
      (draw-on-tile q/ellipse x y)
      (q/no-stroke))))

(defn draw-fruit [game-state tile]
  (let [{capacity :capacity amount :amount} (get-in (tile-info game-state tile) [:deposits :food])
        dots (when (and capacity amount) (take (fruit-count amount capacity) (fruit-slots tile)))
        [px py] (tile->pixel tile)]
    (q/fill 255 0 0)
    (doseq [[dx dy] dots] (q/ellipse (+ px dx) (+ py dy) 2 2))))

(defn draw-world [app-state]
  (let [game-state (:game app-state)
        {:keys [units grid]} game-state
        {:keys [width height]} grid]
    (doseq [[x y] (coords width height)
            :let [t (terrain-at grid [x y])
                  [r g b] (terrain-color t (get-in game-state [:time :tick] 0))]]

      (q/fill r g b)
      (draw-on-tile q/rect x y)
      (draw-fruit game-state [x y]))

    (doseq [unit (vals units)]
      (draw-unit unit app-state))
    (when-let [rejected-move (get-in app-state [:ui :rejected-move])]
      (draw-rejected-move rejected-move))
    (draw-bar app-state)
    (update-inspector (:game app-state) (:events app-state))))

(defn handle-move-error [tile app-state]
  (assoc-in app-state [:ui :rejected-move] {:tile tile :frames-remaining rejected-move-frames}))

(defn on-hover [app-state mouse-event]
  (let [{:keys [x y]} mouse-event
        {width :width height :height} (get-in app-state [:game :grid])
        tile (pixel->tile [x y])]
    (cond-> app-state
      (in-bounds? tile width height) (assoc-in [:ui :hovered] tile))))

(defn on-click [app-state click-event]
  (let [{:keys [x y button]} click-event
        tile (pixel->tile [x y])]
    (or (case button
          :left (let [unit (unit-at-pixel [x y] app-state)]
                  (assoc-in app-state [:ui :selected] (:id unit)))
          :right (when-let [selected (get-in app-state [:ui :selected])]
                   (let [result (handle (:game app-state) {:cmd :move-unit :unit-id selected :to tile})]
                     (if (:error result)
                       (handle-move-error tile app-state)
                       (assoc app-state :game (:state result)))))
          nil)
        app-state)))

(defn setup []
  (q/no-stroke)
  (q/ellipse-mode :corner)
  (q/frame-rate 30))

(defn toggle-pause [app-state]
  (update-in app-state [:ui :paused?] not))

(defn tick-game [app-state]
  (let [result (handle (:game app-state) {:cmd :tick})]
    (if (:error result)
      app-state
      (-> app-state
          (assoc-in [:ui :animations] (unit-animations (:game app-state) (:state result)))
          (update :events into (:events result))
          (assoc :game (:state result))))))

(defn advance-feedback [app-state]
  (if-let [rejected-move (get-in app-state [:ui :rejected-move])]
    (let [remaining (dec (:frames-remaining rejected-move))]
      (if (pos? remaining)
        (assoc-in app-state [:ui :rejected-move :frames-remaining] remaining)
        (update app-state :ui dissoc :rejected-move)))
    app-state))

(defn advance-frame [app-state]
  (let [stepped-state (advance-feedback app-state)]
    (if  (get-in stepped-state [:ui :paused?])
      stepped-state
      (let [ticked-state (update-in stepped-state [:ui :frames-since-tick] #(mod (inc %) frames-per-tick))
            frame (get-in ticked-state [:ui :frames-since-tick])]
        (if (= frame 0)
          (tick-game ticked-state)
          ticked-state)))))

(defn -main [& _]
  (start-inspector)
  (let [{:keys [width height]} (:grid initial-state)]
    (q/sketch
     :title "rts.engine"
     :size [(* tile-size width) (+ (* tile-size height) status-bar-height)]
     :middleware [m/fun-mode]
     :setup  (fn [] (setup) {:game initial-state :ui {:paused? false :frames-since-tick 0}})
     :update advance-frame
     :draw draw-world
     :mouse-moved on-hover
     :mouse-pressed on-click
     :key-pressed (fn [state _]
                    (if (= (q/key-code) 32)  ; 32 is SPACE
                      (toggle-pause state)
                      state)))))
