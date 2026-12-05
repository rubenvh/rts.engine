(ns rts.domain.terrain-test
	(:require [clojure.test :refer [deftest is]]
						[rts.domain.terrain :refer [move-cost passable?]]))

(deftest terrain-has-movement-costs
	(is (= 1 (move-cost :grass)))
	(is (= 3 (move-cost :forest)))
	(is (nil? (move-cost :water))))

(deftest passability-derives-from-cost
	(is (passable? :grass))
	(is (passable? :forest))
	(is (not (passable? :water))))
