(ns rts.domain.state-test
  (:require [clojure.test :refer [deftest is]]
            [rts.domain.state :refer [evolve tile-info unit-at]]))

(deftest tile-info-describes-terrain-and-deposits
  (let [state {:grid {:width 6 :height 6
                      :tiles {[2 3] :forest [4 4] :forest [1 1] :water}}
               :deposits {[2 3] {:food 37}}}]
    ;; a stocked forest: amount from the state, max from the terrain table
    (is (= {:terrain :forest :deposits {:food {:amount 37 :capacity 50}}}
           (tile-info state [2 3])))
    ;; a forest with no deposit entry is exhausted: nothing to gather, same max
    (is (= {:terrain :forest :deposits {:food {:amount 0 :capacity 50}}}
           (tile-info state [4 4])))
    ;; terrain that holds no deposits, and untiled positions default to grass
    (is (= {:terrain :water :deposits {}} (tile-info state [1 1])))
    (is (= {:terrain :grass :deposits {}} (tile-info state [0 0])))))

(deftest tile-info-outside-the-map-is-nil
  (let [state {:grid {:width 6 :height 6}}]
    (is (nil? (tile-info state [6 0])))
    (is (nil? (tile-info state [0 -1])))))

(deftest evolves-unit-spawned-event
  (is (= {:units {1 {:id 1 :type :worker :position [2 3] :path []}}}
         (evolve {:units {}}
                 {:type :unit-spawned
                  :unit-id 1
                  :unit-type :worker
                  :position [2 3]}))))

(deftest leaves-state-unchanged-for-unknown-event
  (is (= {:units {1 {:type :worker :position [2 3]}}}
         (evolve {:units {1 {:type :worker :position [2 3]}}}
                 {:type :unknown}))))

(deftest evolves-unit-moved-event
  (is (= {:units {1 {:id 1 :type :worker :position [4 5]}}}
         (evolve {:units {1 {:id 1 :type :worker :position [2 3]}}}
                 {:type :unit-moved
                  :unit-id 1
                  :position [4 5]}))))

(deftest evolves-food-gathered-event
  (is (= {:resources {:food 7}}
         (evolve {:resources {:food 4}}
                 {:type :food-gathered :amount 3}))))

(deftest evolves-food-gathered-event-depletes-tile-stock
  (is (= {:resources {:food 3}
          :deposits {[2 3] {:food 1} [0 0] {:food 5}}}
         (evolve {:deposits {[2 3] {:food 4} [0 0] {:food 5}}}
                 {:type :food-gathered :amount 3 :position [2 3]}))))

(deftest evolves-food-gathered-event-from-nothing
  (is (= {:resources {:food 3}}
         (evolve {}
                 {:type :food-gathered :amount 3}))))

(deftest evolves-deposits-regrown-event
  (is (= {:deposits {[2 3] {:food 4.5} [0 0] {:food 5}}}
         (evolve {:deposits {[2 3] {:food 4} [0 0] {:food 5}}}
                 {:type :deposits-regrown :changes {[2 3] {:food 0.5}}})))
  ;; an exhausted tile has no entry yet; it grows from nothing, and withering lowers a stock
  (is (= {:deposits {[2 3] {:food 0.5} [0 0] {:food 3}}}
         (evolve {:deposits {[0 0] {:food 5}}}
                 {:type :deposits-regrown
                  :changes {[2 3] {:food 0.5} [0 0] {:food -2}}}))))

(deftest evolves-food-consumed-event
  (is (= {:resources {:food 4}}
         (evolve {:resources {:food 7}}
                 {:type :food-consumed :amount 3}))))

(deftest food-never-goes-below-zero
  (is (= {:resources {:food 0}}
         (evolve {:resources {:food 2}}
                 {:type :food-consumed :amount 5})))
  (is (= {:resources {:food 0}}
         (evolve {}
                 {:type :food-consumed :amount 5}))))

(deftest evolves-time-passed-event
  (is (= {:time {:tick 1}}
         (evolve {} {:type :time-passed})))
  (is (= {:time {:tick 5}}
         (evolve {:time {:tick 4}} {:type :time-passed}))))

(deftest finds-unit-id-at-position
  (let [state {:units {1 {:type :forager :position [2 3]}
                       7 {:type :hunter :position [0 0]}}}]
    (is (= 1 (unit-at state [2 3])))
    (is (= 7 (unit-at state [0 0])))
    (is (nil? (unit-at state [5 5])))
    (is (nil? (unit-at {} [2 3])))))

(deftest evolves-unit-destination-calculated-event
  (is (= {:units {1 {:type :worker :position [2 3] :path [[3 3] [4 3]]}}}
         (evolve {:units {1 {:type :worker :position [2 3]}}}
                 {:type :unit-destination-calculated
                  :unit-id 1
                  :path [[3 3] [4 3]]}))))

(deftest unit-destination-calculated-overwrites-existing-path
  (is (= {:units {1 {:type :worker :position [2 3] :path [[5 5] [6 5]]}}}
         (evolve {:units {1 {:type :worker :position [2 3] :path [[3 3] [4 3]]}}}
                 {:type :unit-destination-calculated
                  :unit-id 1
                  :path [[5 5] [6 5]]}))))

(deftest replays-events-in-order
  (is (= {:units {1 {:id 1 :type :worker :position [4 5] :path []}}}
         (reduce evolve
                 {:units {}}
                 [{:type :unit-spawned
                   :unit-id 1
                   :unit-type :worker
                   :position [2 3]}
                  {:type :unit-moved
                   :unit-id 1
                   :position [4 5]}]))))
