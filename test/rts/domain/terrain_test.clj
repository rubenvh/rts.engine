(ns rts.domain.terrain-test
	(:require [clojure.test :refer [deftest is]]
						[rts.domain.terrain :refer [move-cost passable? terrain-deposits]]))

(deftest forest-declares-food-deposit-with-capacity-and-regrowth
	(let [{:keys [max regrow-ticks]} (:food (terrain-deposits :forest))]
		(is (pos? max))
		(is (pos? regrow-ticks))))

(deftest terrain-without-deposits-has-none
	(is (nil? (terrain-deposits :grass)))
	(is (nil? (terrain-deposits :water)))
	(is (nil? (terrain-deposits :unknown))))

(deftest terrain-has-movement-costs
	(is (= 1 (move-cost :grass)))
	(is (= 3 (move-cost :forest)))
	(is (nil? (move-cost :water))))

(deftest passability-derives-from-cost
	(is (passable? :grass))
	(is (passable? :forest))
	(is (not (passable? :water))))
