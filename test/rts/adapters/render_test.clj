(ns rts.adapters.render-test
  (:require [clojure.test :refer [deftest is]]
            [quil.core :as q]
            [rts.adapters.render :as render
             :refer [advance-frame blend display-position fruit-count fruit-slots hover-text max-fruit on-click on-hover palette pixel->tile status-text terrain-color tick-game tile-info-text tile-size]]
            [rts.domain.time :refer [ticks-per-season]]))

(deftest terrain-colors-are-distinct-rgb-triples
  (let [colors (map #(terrain-color % 0) [:grass :forest :water])]
    (is (every? (fn [[r g b :as c]]
                  (and (= 3 (count c))
                       (every? #(<= 0 % 255) [r g b])))
                colors))
    (is (= 3 (count (set colors))))))

(deftest terrain-color-blends-through-the-year
  (let [{:keys [spring summer winter]} (:forest palette)
        mid (quot ticks-per-season 2)]
    ;; canonical color peaks mid-season
    (is (= spring (terrain-color :forest mid)))
    ;; at a season boundary we're halfway between the two canonicals
    (is (= (blend spring summer 1/2)
           (terrain-color :forest ticks-per-season)))
    ;; the year wraps: tick 0 is halfway from winter back to spring
    (is (= (blend winter spring 1/2)
           (terrain-color :forest 0)))))

(deftest blend-mixes-two-colors-by-progress
  (is (= [10 20 30] (blend [10 20 30] [20 40 60] 0)))
  (is (= [20 40 60] (blend [10 20 30] [20 40 60] 1)))
  (is (= [15 30 45] (blend [10 20 30] [20 40 60] 1/2)))
  (is (= [10 80 50] (blend [0 100 40] [40 20 80] 1/4))))

(deftest display-position-interpolates-the-active-segment
  (let [unit {:id 1 :position [3 3] :path [[4 2]]}
        animation {:from [2 3] :to [3 3]}]
    (is (= [2 3] (display-position unit animation 0)))
    (is (= [5/2 3] (display-position unit animation 1/2)))
    (is (= [3 3] (display-position unit animation 1))))
  (is (= [15/4 9/4]
         (display-position {:id 1 :position [3 3]}
                           {:from [4 2] :to [3 3]}
                           1/4))))

(deftest display-position-without-animation-uses-domain-position
  (is (= [3 3]
         (display-position {:id 1 :position [3 3] :path [[4 2]]}
                           nil
                           1/2))))

(deftest ticking-records-only-current-movement-animations
  (let [app-state {:game {:grid {:width 3 :height 2}
                          :time {:tick 0}
                          :units {1 {:id 1 :type :hunter :position [0 0] :path [[1 0]]}
                                  2 {:id 2 :type :hunter :position [2 1] :path []}}}
                   :events []
                   :ui {:selected 1
                        :animations {2 {:from [1 1] :to [2 1]}}}}
        after-tick (tick-game app-state)]
    (is (= {1 {:from [0 0] :to [1 0]}}
           (get-in after-tick [:ui :animations])))
    (is (= {}
           (get-in (tick-game after-tick) [:ui :animations])))))

(deftest advancing-frames-respects-pause-and-tick-boundary
  (let [app-state {:game {:grid {:width 3 :height 2}
                          :time {:tick 0}
                          :units {}}
                   :events []
                   :ui {:paused? false :frames-since-tick 0}}
        after-one (advance-frame app-state)
        paused (assoc-in after-one [:ui :paused?] true)
        before-tick (nth (iterate advance-frame app-state) 29)
        after-tick (advance-frame before-tick)]
    (is (= 1 (get-in after-one [:ui :frames-since-tick])))
    (is (= paused (advance-frame paused)))
    (is (= 0 (get-in before-tick [:game :time :tick])))
    (is (= 29 (get-in before-tick [:ui :frames-since-tick])))
    (is (= 1 (get-in after-tick [:game :time :tick])))
    (is (= 0 (get-in after-tick [:ui :frames-since-tick])))))

(deftest rejected-move-expires-even-when-paused
  (let [state {:game {:time {:tick 0}}
               :ui {:paused? true
                    :frames-since-tick 10
                    :rejected-move {:tile [2 0] :frames-remaining 2}}}
        paused-frame (advance-frame state)
        expired (advance-frame paused-frame)
        running-frame (advance-frame (assoc-in state [:ui :paused?] false))]
    (is (= {:tile [2 0] :frames-remaining 1}
           (get-in paused-frame [:ui :rejected-move])))
    (is (= (:game state) (:game paused-frame)))
    (is (= 10 (get-in paused-frame [:ui :frames-since-tick])))
    (is (not (contains? (:ui expired) :rejected-move)))
    (is (= 1 (get-in running-frame [:ui :rejected-move :frames-remaining])))
    (is (= 11 (get-in running-frame [:ui :frames-since-tick])))))

(deftest draws-selected-unit-at-its-animated-position
  (let [unit {:id 1 :position [3 3] :path []}
        app-state {:ui {:selected 1
                        :frames-since-tick 15
                        :animations {1 {:from [2 3] :to [3 3]}}}}
        drawn-positions (atom [])]
    (with-redefs [q/fill (fn [& _])
                  q/no-fill (fn [])
                  q/stroke (fn [& _])
                  q/stroke-weight (fn [& _])
                  q/no-stroke (fn [])
                  render/draw-on-tile (fn [_ x y] (swap! drawn-positions conj [x y]))]
      (render/draw-unit unit app-state))
    (is (= [[5/2 3] [5/2 3]] @drawn-positions))))

(deftest draws-rejected-move-with-fading-red-stroke
  (let [strokes (atom [])
        ellipses (atom [])]
    (with-redefs [q/stroke (fn [& args] (swap! strokes conj args))
                  q/stroke-weight (fn [& _])
                  q/no-stroke (fn [])
                  q/no-fill (fn [])
                  q/ellipse-mode (fn [& _])
                  q/ellipse (fn [& args] (swap! ellipses conj args))]
      (render/draw-rejected-move {:tile [2 0] :frames-remaining render/rejected-move-frames})
      (render/draw-rejected-move {:tile [2 0] :frames-remaining (/ render/rejected-move-frames 2)}))
    (is (= [255 0 0] (take 3 (first @strokes))))
    (is (= [255 0 0] (take 3 (second @strokes))))
    (is (== 255 (nth (first @strokes) 3)))
    (is (== 127.5 (nth (second @strokes) 3)))
    (is (= [[60 12] [60 12]] (map #(take 2 %) @ellipses)))))

(deftest converts-pixel-to-tile-coordinates
  ;; tile-size is 24: a tile spans pixels 0-23, 24-47, ...
  (is (= [0 0] (pixel->tile [0 0])))
  (is (= [0 0] (pixel->tile [23 23])))
  (is (= [1 0] (pixel->tile [24 5])))
  (is (= [2 3] (pixel->tile [60 85]))))

(deftest left-click-selects-and-deselects
  (let [state {:game {:units {1 {:id 1 :type :forager :position [2 3]}
                              7 {:id 7 :type :hunter :position [0 0]}}}
               :ui {:frames-since-tick 0}}]
    ;; tile [2 3] spans pixels x 48-71, y 72-95
    (is (= 1 (get-in (on-click state {:x 50 :y 80 :button :left})
                     [:ui :selected])))
    (is (= 7 (get-in (on-click state {:x 10 :y 10 :button :left})
                     [:ui :selected])))
    ;; empty ground: deselect
    (is (nil? (get-in (on-click (assoc-in state [:ui :selected] 1)
                                {:x 120 :y 120 :button :left})
                      [:ui :selected])))))

(deftest left-click-selects-unit-at-its-animated-position
  (let [state {:game {:units {1 {:id 1 :type :hunter :position [3 3]}}}
               :ui {:frames-since-tick 15
                    :animations {1 {:from [2 3] :to [3 3]}}}}]
    (is (= 1 (get-in (on-click state {:x 64 :y 84 :button :left})
                     [:ui :selected])))
    (is (nil? (get-in (on-click (assoc-in state [:ui :selected] 1)
                                {:x 90 :y 84 :button :left})
                      [:ui :selected])))))

(deftest right-click-moves-the-selected-unit
	(let [;; Fill grid so [5 3] is reachable, but [6 3] is off-map
				game {:grid {:width 6 :height 6 
					   :tiles {[0 0] :grass [1 0] :grass [2 0] :grass [3 0] :grass [4 0] :grass [5 0] :grass
					           [0 1] :grass [1 1] :grass [2 1] :grass [3 1] :grass [4 1] :grass [5 1] :grass
					           [0 2] :grass [1 2] :grass [2 2] :grass [3 2] :grass [4 2] :grass [5 2] :grass
					           [0 3] :grass [1 3] :grass [2 3] :grass [3 3] :grass [4 3] :grass [5 3] :grass
					           [0 4] :grass [1 4] :grass [2 4] :grass [3 4] :grass [4 4] :grass [5 4] :grass
					           [0 5] :grass [1 5] :grass [2 5] :grass [3 5] :grass [4 5] :grass [5 5] :grass}}
    					:units {1 {:type :forager :position [2 3]}}}
    		state {:game game :ui {:selected 1}}]
    ;; adjacent tile [3 3] = pixels x 72-95, y 72-95
    (let [result (on-click state {:x 80 :y 80 :button :right})]
      (is (some? (get-in result [:game :units 1 :path])))
      (is (= [3 3] (first (get-in result [:game :units 1 :path])))))
    ;; nothing selected: nothing happens
    (is (= (assoc-in state [:ui :selected] nil)
    			 (on-click (assoc-in state [:ui :selected] nil)
    								 {:x 80 :y 80 :button :right})))
    ;; out of bounds: game unchanged, rejection recorded
    (let [result (on-click state {:x 200 :y 80 :button :right})]
      (is (= game (:game result)))
      (is (= {:tile [8 3] :frames-remaining render/rejected-move-frames}
             (get-in result [:ui :rejected-move]))))))

(deftest hover-records-the-tile-under-the-mouse
  (let [state {:game {:grid {:width 6 :height 6 :tiles {}}}
               :ui {:selected 1}}
        hovered (on-hover state {:x 50 :y 80})]
    ;; tile [2 3] spans pixels x 48-71, y 72-95
    (is (= [2 3] (get-in hovered [:ui :hovered])))
    (is (= 1 (get-in hovered [:ui :selected])))
    ;; off the map: the last hovered tile stays
    (is (= [2 3] (get-in (on-hover hovered {:x 200 :y 80}) [:ui :hovered])))))

(deftest tile-info-text-describes-the-tile
  (is (= "grass" (tile-info-text {:terrain :grass :deposits {}})))
  (is (= "forest (37/50 food)"
         (tile-info-text {:terrain :forest :deposits {:food {:amount 37 :capacity 50}}})))
  ;; an exhausted forest still shows its capacity
  (is (= "forest (0/50 food)"
         (tile-info-text {:terrain :forest :deposits {:food {:amount 0 :capacity 50}}}))))

(deftest hover-text-describes-the-hovered-tile
  (let [game {:grid {:width 2 :height 1 :tiles {[0 0] :grass [1 0] :forest}}
              :deposits {[1 0] {:food 37}}}]
    (is (nil? (hover-text game {})))
    (is (= "grass" (hover-text game {:hovered [0 0]})))
    (is (= "forest (37/50 food)" (hover-text game {:hovered [1 0]})))))

(deftest fruit-count-grows-with-the-deposit-ratio
  (is (= max-fruit (fruit-count 50 50)))
  (is (= 0 (fruit-count 0 50)))
  ;; half full: about half the dots, whether max-fruit is odd or even
  (is (<= (/ max-fruit 2) (fruit-count 25 50) (inc (/ max-fruit 2))))
  ;; any stock at all shows at least one dot
  (is (= 1 (fruit-count 1 50))))

(deftest fruit-slots-are-a-fixed-layout-per-tile
  (let [slots (fruit-slots [3 4])]
    (is (= max-fruit (count slots)))
    (is (= slots (fruit-slots [3 4])))
    (is (not= slots (fruit-slots [4 3])))
    ;; offsets stay inside the tile
    (is (every? (fn [[dx dy]] (and (< -1 dx tile-size) (< -1 dy tile-size))) slots))))

(deftest rejected-move-records-feedback-without-changing-the-game
  (let [game {:grid {:width 3 :height 1 :tiles {[1 0] :water}}
              :units {1 {:id 1 :type :hunter :position [0 0] :path []}}}
        state {:game game :ui {:selected 1 :paused? true}}
        result (on-click state {:x 60 :y 10 :button :right})]
    (is (= game (:game result)))
    (is (= {:tile [2 0] :frames-remaining render/rejected-move-frames}
           (get-in result [:ui :rejected-move])))))

(deftest status-text-shows-food-day-and-season
  (is (= "food: 3 | day 26, autumn"
         (status-text {:resources {:food 3} :time {:tick 250}} {:paused? false})))
  (is (= "food: 0 | day 801, spring"
         (status-text {:resources {:food 0} :time {:tick 8000}} {:paused? false}))))

(deftest fractional-amounts-are-shown-with-at-most-one-decimal
  (is (= "forest (0.5/50 food)"
         (tile-info-text {:terrain :forest :deposits {:food {:amount 0.5 :capacity 50}}})))
  ;; float noise is rounded away, whole numbers stay whole
  (is (= "forest (0.3/50 food)"
         (tile-info-text {:terrain :forest :deposits {:food {:amount (+ 0.1 0.2) :capacity 50}}})))
  (is (= "forest (37/50 food)"
         (tile-info-text {:terrain :forest :deposits {:food {:amount 37.0 :capacity 50}}})))
  (is (= "food: 4.5 | day 1, spring"
         (status-text {:resources {:food 4.5} :time {:tick 0}} {:paused? false}))))
