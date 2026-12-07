(ns rts.domain.pathfinding-test
	(:require [clojure.test :refer [deftest is]]
						[rts.domain.grid :refer [coords]]
						[rts.domain.pathfinding :refer [find-path]]
						[rts.domain.terrain :refer [passable?]]))

(deftest finds-shortest-path-on-open-ground
	(let [grid {:width 5 :height 5}
				tiles {[0 0] :grass [1 0] :grass [2 0] :grass [3 0] :grass [4 0] :grass
							 [0 1] :grass [1 1] :grass [2 1] :grass [3 1] :grass [4 1] :grass
							 [0 2] :grass [1 2] :grass [2 2] :grass [3 2] :grass [4 2] :grass}
				passable (fn [pos] (let [t (get tiles pos :grass)] (passable? t)))]
		;; straight line — any shortest path of length 3 is fine
        (let [path (find-path grid passable [0 0] [2 0])]
            (is (= 3 (count path)))
            (is (= [0 0] (first path)))
            (is (= [2 0] (last path))))))

(deftest finds-path-around-obstacles
	(let [grid {:width 5 :height 5}
				tiles {[0 0] :grass [1 0] :grass [2 0] :water
							 [0 1] :grass [1 1] :grass [2 1] :grass
							 [0 2] :grass [1 2] :grass [2 2] :grass}
				passable (fn [pos] (let [t (get tiles pos :grass)] (passable? t)))]
		;; can't go through water at [2 0], must navigate around
		(let [path (find-path grid passable [0 0] [2 2])]
			(is (some? path))
			(is (= [0 0] (first path)))
			(is (= [2 2] (last path)))
			;; verify no water tiles in path
			(is (every? #(not= :water (get tiles % :grass)) path)))))

(deftest avoids-impassable-terrain
	(let [grid {:width 5 :height 5}
				tiles {[0 0] :grass [1 0] :grass [2 0] :water
							 [0 1] :grass [1 1] :grass [2 1] :grass
							 [0 2] :grass [1 2] :grass [2 2] :grass}
				passable (fn [pos] (let [t (get tiles pos :grass)] (passable? t)))]
		;; can't go straight through water, must go around
		(let [path (find-path grid passable [0 0] [2 2])]
			(is (some? path))
			(is (= [0 0] (first path)))
			(is (= [2 2] (last path)))
			;; verify no water tiles in path
			(is (every? #(not= :water (get tiles % :grass)) path)))))

(deftest finds-direct-diagonal-path-first-quadrant
	(let [grid {:width 10 :height 10}
				;; all grass, no obstacles
				passable (fn [pos] true)]
		;; diagonal movement: from [5 5] to [7 3] (x+2, y-2)
		(let [path (find-path grid passable [5 5] [7 3])]
			(is (some? path) "Path should exist")
			(is (= [5 5] (first path)) "Path starts at [5 5]")
			(is (= [7 3] (last path)) "Path ends at [7 3]")
			;; Two diagonal moves, including both endpoints.
			(is (= 3 (count path))
				(str "Expected 3 positions, got " (count path) ". Path: " path)))))

(deftest returns-nil-when-goal-unreachable
	(let [grid {:width 5 :height 5}
				;; Create an island of grass at [0 0] surrounded by water
				tiles {[0 0] :grass [1 0] :water [2 0] :water [3 0] :water [4 0] :water
							 [0 1] :water [1 1] :water [2 1] :water [3 1] :water [4 1] :water
							 [0 2] :water [1 2] :water [2 2] :water [3 2] :water [4 2] :water
							 [0 3] :water [1 3] :water [2 3] :water [3 3] :water [4 3] :water
							 [0 4] :water [1 4] :water [2 4] :water [3 4] :water [4 4] :grass}
				passable (fn [pos] (let [t (get tiles pos :grass)] (passable? t)))]
		(is (nil? (find-path grid passable [0 0] [4 4])))))

