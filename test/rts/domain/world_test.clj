(ns rts.domain.world-test
	(:require [clojure.test :refer [deftest is]]
            [rts.domain.grid :refer [adjacent? terrain-at]]
            [rts.domain.pathfinding :refer [find-path]]
            [rts.domain.terrain :refer [passable?]]
						[rts.domain.world :refer [fill-deposits initial-state maze-state]]))

(deftest world-has-a-playable-map
	(let [{:keys [grid units]} initial-state
				tiles (vals (:tiles grid))]
		(is (pos? (:width grid)))
		(is (pos? (:height grid)))
		(is (some #{:water} tiles))
		(is (some #{:forest} tiles))
		(is (some #(= :forager (:type %)) (vals units)))))

(deftest fill-deposits-stocks-only-tiles-whose-terrain-holds-deposits
  (let [state (fill-deposits {:grid {:width 4 :height 1
                                     :tiles {[0 0] :forest [1 0] :grass [2 0] :water}}})]
    (is (= {[0 0] {:food 50}} (:deposits state)))))

(deftest maze-has-a-long-traversable-route
  (let [{:keys [grid units]} maze-state
        start (get-in units [1 :position])
        passable (fn [pos] (passable? (terrain-at grid pos)))
        path (find-path grid passable start [7 7])]
    (is (some #{:water} (vals (:tiles grid))))
    (is (some #{:forest} (vals (:tiles grid))))
    (is (= start (first path)))
    (is (= [7 7] (last path)))
    (is (> (count path) 200))
    (is (every? passable path))
    (is (every? (fn [[a b]] (adjacent? a b)) (partition 2 1 path)))))
